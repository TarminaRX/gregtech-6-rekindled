package gregtech.recipe;

import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.item.UsbData;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTools;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What an autocrafter makes of plans on USB sticks, and how it differs from a crafting grid. */
@ExtendWith(EphemeralTestServerProvider.class)
public class AutocrafterRecipesTest {
    private static final int SLOTS = 9;

    /** A stick with a grid of nine items, as a scanner would write it. AIR is an empty place. */
    public static ItemStack planFor(Level level, Item... grid) {
        return planFor(level, Arrays.stream(grid).map(ItemStack::new).toArray(ItemStack[]::new));
    }

    private static ItemStack planFor(Level level, ItemStack... grid) {
        ListTag places = new ListTag();
        for (int place = 0; place < SLOTS; place++) places.add(place < grid.length ? grid[place].saveOptional(level.registryAccess()) : new CompoundTag());
        CompoundTag content = new CompoundTag();
        content.put("grid", places);
        content.put("result", new CompoundTag());
        return new UsbData(1, UsbData.BLUEPRINT, content).writeTo(GTTechnology.get(32001).toStack());
    }

    private static List<ItemStack> machine(ItemStack stick, ItemStack... ingredients) {
        List<ItemStack> slots = new ArrayList<>(Arrays.asList(ingredients));
        while (slots.size() < SLOTS) slots.add(ItemStack.EMPTY);
        slots.add(stick);
        return slots;
    }

    /** Such as "3 oak_planks > 2 oak_stairs, 512 ticks". */
    private static String describe(Level level, ItemStack stick, ItemStack... ingredients) {
        return AutocrafterRecipes.AUTOCRAFTER.find(level, new MachineInputs(machine(stick, ingredients), List.of())).map(recipe -> {
            assertEquals(16, recipe.energyPerTick());
            List<String> inputs = recipe.inputs().stream().map(input -> input.usedCount() + " " + input.item().getItem()).toList();
            List<String> outputs = recipe.outputs().stream().map(output -> output.item().getCount() + " " + output.item().getItem()).toList();
            return (String.join(" + ", inputs) + " > " + String.join(" + ", outputs) + ", " + recipe.duration() + " ticks").replace("minecraft:", "");
        }).orElse("nothing");
    }

    private static ItemStack stack(Item item) {
        return new ItemStack(item, 64);
    }

    @Test
    void plansAreCrafted(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        Item plank = Items.OAK_PLANKS;
        ItemStack table = planFor(level, plank, plank, Items.AIR, plank, plank);
        assertEquals("4 oak_planks > 1 crafting_table, 1024 ticks", describe(level, table, stack(plank)));
        // Only exactly what is on the plan.
        assertEquals("nothing", describe(level, table, stack(Items.BIRCH_PLANKS)));
        assertEquals("nothing", describe(level, table, new ItemStack(plank, 3)));
        assertEquals("nothing", describe(level, table));
        // Large amounts are split up as far as they go.
        ItemStack stairs = planFor(level, plank, Items.AIR, Items.AIR, plank, plank, Items.AIR, plank, plank, plank);
        assertEquals("3 oak_planks > 2 oak_stairs, 512 ticks", describe(level, stairs, stack(plank)));
        ItemStack nonsense = planFor(level, Items.DIRT, Items.DIAMOND);
        assertEquals("nothing", describe(level, nonsense, stack(Items.DIRT), stack(Items.DIAMOND)));
    }

    @Test
    void containersComeBack(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        // Food replaces the cake of vanilla, so honey stands in for milk.
        Item honey = Items.HONEY_BOTTLE;
        ItemStack block = planFor(level, honey, honey, Items.AIR, honey, honey);
        assertEquals("4 honey_bottle > 1 honey_block + 1 glass_bottle + 1 glass_bottle + 1 glass_bottle + 1 glass_bottle, 1024 ticks",
                describe(level, block, new ItemStack(honey, 16)));
    }

    @Test
    void toolsNeedAHand(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        ItemStack hammer = GTTools.HARD_HAMMER.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack plate = MaterialItemLookup.stack("plate", MaterialCatalog.get().material("Bronze"), 1);
        ItemStack plan = planFor(level, plate, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, hammer);
        assertFalse(Crafting.craft(server, 2, 2, plate, ItemStack.EMPTY, ItemStack.EMPTY, hammer).isEmpty(), "A small gear by hand");
        assertEquals("nothing", describe(level, plan, hammer, plate.copyWithCount(64)));
    }

    /** That is what boxinators are for. */
    @Test
    void piecesAreNotJoinedOrSplit(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        Item[] ingots = new Item[SLOTS];
        Arrays.fill(ingots, Items.IRON_INGOT);
        assertEquals("nothing", describe(level, planFor(level, Items.IRON_INGOT), stack(Items.IRON_INGOT)));
        assertEquals("nothing", describe(level, planFor(level, Items.AIR, Items.IRON_INGOT), stack(Items.IRON_INGOT)));
        assertEquals("nothing", describe(level, planFor(level, ingots), stack(Items.IRON_INGOT)));
        // Vanilla's own blocks are an exception, wherever they lie.
        for (int place = 0; place < SLOTS; place++) {
            Item[] grid = new Item[SLOTS];
            Arrays.fill(grid, Items.AIR);
            grid[place] = Items.IRON_BLOCK;
            assertEquals("1 iron_block > 9 iron_ingot, 1024 ticks", describe(level, planFor(level, grid), stack(Items.IRON_BLOCK)));
            grid[place] = Items.EMERALD_BLOCK;
            assertEquals("1 emerald_block > 9 emerald, 1024 ticks", describe(level, planFor(level, grid), stack(Items.EMERALD_BLOCK)));
        }
        Item glowstone = Items.GLOWSTONE_DUST;
        assertEquals("4 glowstone_dust > 1 glowstone, 1024 ticks", describe(level, planFor(level, glowstone, glowstone, Items.AIR, glowstone, glowstone), stack(glowstone)));
    }

    @Test
    void onlySticksWithPlansWork(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        // Bread comes from dough only.
        Item wheat = Items.WHEAT;
        ItemStack plan = planFor(level, wheat, wheat, wheat, wheat, wheat, wheat, wheat, wheat, wheat);
        UsbData data = UsbData.of(plan).orElseThrow();
        for (int version = 1; version <= 4; version++) {
            assertEquals("9 wheat > 1 hay_block, 1024 ticks", describe(level, data.writeTo(GTTechnology.get(32000 + version).toStack()), stack(Items.WHEAT)));
            // Cables have nothing on them, and drives belong into a switch.
            assertEquals("nothing", describe(level, data.writeTo(GTTechnology.get(32010 + version).toStack()), stack(Items.WHEAT)));
            assertEquals("nothing", describe(level, data.writeTo(GTTechnology.get(32020 + version).toStack()), stack(Items.WHEAT)));
        }
        assertEquals("nothing", describe(level, GTTechnology.get(32001).toStack(), stack(Items.WHEAT)));
        assertEquals("nothing", describe(level, new UsbData(1, UsbData.BOOK, data.content()).writeTo(plan), stack(Items.WHEAT)));
        assertEquals("nothing", describe(level, new UsbData(1, UsbData.BLUEPRINT, new CompoundTag()).writeTo(plan), stack(Items.WHEAT)));

        BlueprintCrafting source = (BlueprintCrafting) AutocrafterRecipes.AUTOCRAFTER.sources().getFirst();
        assertTrue(source.accepts(level, new ItemStack(Items.WHEAT), new MachineInputs(machine(plan), List.of())));
        assertFalse(source.accepts(level, new ItemStack(Items.EGG), new MachineInputs(machine(plan), List.of())));
        assertFalse(source.accepts(level, new ItemStack(Items.WHEAT), new MachineInputs(machine(ItemStack.EMPTY), List.of())));
    }

    @Test
    void searchingIsFast(MinecraftServer server) {
        Level level = TestLevels.overworld(server);
        // The second is worse, because no recipe matches.
        for (ItemStack plan : List.of(planFor(level, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT, Items.WHEAT), planFor(level, Items.DIRT, Items.EGG))) {
            MachineInputs inputs = new MachineInputs(machine(plan, stack(Items.WHEAT)), List.of());
            long first = System.nanoTime();
            AutocrafterRecipes.AUTOCRAFTER.find(level, inputs);
            first = System.nanoTime() - first;
            long best = Long.MAX_VALUE;
            for (int round = 0; round < 5; round++) {
                long start = System.nanoTime();
                for (int i = 0; i < 20_000; i++) AutocrafterRecipes.AUTOCRAFTER.find(level, inputs);
                best = Math.min(best, (System.nanoTime() - start) / 20_000);
            }
            GregTech.LOGGER.info("The first search for a plan takes {} us, every other {} ns", first / 1000, best);
            assertTrue(best < 20_000, best + " ns");
        }
    }
}
