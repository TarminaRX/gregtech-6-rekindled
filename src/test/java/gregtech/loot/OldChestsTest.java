package gregtech.loot;

import gregtech.TestLevels;
import gregtech.machine.storage.DungeonLoot;
import gregtech.recipe.Growth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rolls every kind of chest many times and compares it with what the original's own rules give for the exported kinds. */
@ExtendWith(EphemeralTestServerProvider.class)
class OldChestsTest {
    private static final int CHESTS = 4000;
    /** How many standard errors apart the two may be before it counts as a difference. */
    private static final double TOLERANCE = 5;
    /** Nobody notices so little. */
    private static final double NOISE = 0.002;
    private static final BlockPos NOWHERE = new BlockPos(0, 300, 0);

    @Test
    void everyKindHasATableAndAName() {
        assertEquals(18, DungeonLoot.byOldName().size());
        assertEquals(OldChests.order(), DungeonLoot.ALL.stream().map(DungeonLoot.Kind::oldName).toList());
        assertEquals("+Random Gems+", DungeonLoot.byOldName().get("gt.gems").englishName());
        assertEquals("gregtech:chests/gems", DungeonLoot.byOldName().get("gt.gems").table().location().toString());
    }

    @Test
    void entriesWaitOnlyForItemsThatAreMissing() {
        Map<String, Integer> missing = new TreeMap<>();
        OldChests.all().values().forEach(kind -> {
            long waiting = kind.entries().stream().filter(entry -> OldStacks.find(entry).isEmpty()).count();
            if (waiting > 0) missing.put(kind.name(), (int) waiting);
        });
        // Books and cans of food come with other parts of the port.
        Growth.checkMissing(Map.of("bonusChest", 1, "dungeonChest", 2, "gt.books", 17, "gt.matdicts", 844, "gt.misc", 4, "mineshaftCorridor", 1,
                "strongholdLibrary", 2, "villageBlacksmith", 2), missing);
    }

    @Test
    void chestsRollLikeTheOriginal(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (DungeonLoot.Kind kind : DungeonLoot.ALL) {
            OldChests.Kind old = OldChests.named(kind.oldName()).orElseThrow();
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(kind.table()), kind.oldName());
            Map<String, double[]> port = new HashMap<>();
            Map<String, double[]> original = new HashMap<>();
            Random random = new Random(kind.oldName().hashCode());
            for (int chest = 0; chest < CHESTS; chest++) {
                // Seeds next to each other give much the same first numbers, so they come from a random source too, as in a world.
                tally(port, DungeonLoot.roll(level, NOWHERE, kind.table(), random.nextLong()));
                tally(original, simulate(old, random));
            }
            for (String key : port.keySet()) assertTrue(original.containsKey(key), () -> kind.oldName() + " gives what the original never did: " + key);
            List<String> wrong = new ArrayList<>();
            original.forEach((key, counts) -> {
                double[] ours = port.getOrDefault(key, new double[2]);
                double expected = counts[0] / CHESTS;
                double found = ours[0] / CHESTS;
                double error = Math.sqrt(variance(counts) / CHESTS + variance(ours) / CHESTS);
                if (Math.abs(expected - found) > TOLERANCE * error + NOISE * Math.max(1, expected)) wrong.add(key + " " + found + " instead of " + expected);
            });
            assertTrue(wrong.isEmpty(), () -> kind.oldName() + " gives different amounts: " + wrong);
        }
    }

    /** Adds the items of one chest: per key the sum and the sum of squares, over chests. */
    private static void tally(Map<String, double[]> counts, List<ItemStack> chest) {
        Map<String, Integer> here = new HashMap<>();
        chest.forEach(stack -> here.merge(key(stack.getItem(), stack.getComponentsPatch()), stack.getCount(), Integer::sum));
        here.forEach((key, count) -> {
            double[] sums = counts.computeIfAbsent(key, any -> new double[2]);
            sums[0] += count;
            sums[1] += (double) count * count;
        });
    }

    private static double variance(double[] sums) {
        double mean = sums[0] / CHESTS;
        return Math.max(0, sums[1] / CHESTS - mean * mean);
    }

    /** Enchantments are random or need a world, so only the item and its other components count. */
    private static String key(Item item, DataComponentPatch components) {
        DataComponentPatch rest = components.forget(type -> type == DataComponents.ENCHANTMENTS || type == DataComponents.STORED_ENCHANTMENTS);
        return BuiltInRegistries.ITEM.getKey(item) + rest.toString();
    }

    /**
     * What a chest of the original held: {@code ChestGenHooks.getCount}, then {@code WeightedRandomChestContent} with
     * {@code ChestGenHooks.generateStacks} and a random slot for every stack.
     */
    private static List<ItemStack> simulate(OldChests.Kind kind, Random random) {
        List<OldChests.Entry> entries = kind.entries().stream().filter(entry -> OldStacks.find(entry).isPresent()).toList();
        int total = entries.stream().mapToInt(OldChests.Entry::weight).sum();
        int rolls = kind.min() < kind.max() ? kind.min() + random.nextInt(kind.max() - kind.min()) : kind.min();
        List<ItemStack> stacks = new ArrayList<>();
        for (int roll = 0; roll < rolls && total > 0; roll++) {
            int pick = random.nextInt(total);
            OldChests.Entry entry = entries.getFirst();
            for (OldChests.Entry candidate : entries) {
                pick -= candidate.weight();
                if (pick < 0) {
                    entry = candidate;
                    break;
                }
            }
            OldStacks.Found found = OldStacks.find(entry).orElseThrow();
            Item item = found.randomEnchantment() ? Items.ENCHANTED_BOOK : found.item();
            int count = entry.min() + random.nextInt(entry.max() - entry.min() + 1);
            if (count > entry.stackSize()) {
                for (int i = 0; i < count; i++) stacks.add(stack(item, found.components(), 1));
            } else {
                stacks.add(stack(item, found.components(), count));
            }
        }
        // Dispensers put each stack into the next free slot.
        if (kind.name().equals("pyramidJungleDispenser")) return stacks.subList(0, Math.min(stacks.size(), OldChestSlots.USUAL_SLOTS));
        return OldChestSlots.land(stacks, OldChestSlots.USUAL_SLOTS, random::nextInt);
    }

    private static ItemStack stack(Item item, DataComponentPatch components, int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.applyComponents(components);
        return stack;
    }
}
