package gregtech.machine.storage;

import gregtech.GregTech;
import gregtech.loot.OldChestSlots;
import gregtech.loot.OldChests;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Treasure that only appears when somebody opens a chest. Vanilla's ten kinds of chests are those of 1.7.10 as the original
 * left them, and the original has eight kinds of its own, see {@link OldChests}.
 */
public final class DungeonLoot {
    private static final int TRIES = 32;
    private static final String OWN_PREFIX = "gt.";
    private static final int SHELF_SIDE = 14;

    /**
     * A kind of treasure.
     *
     * @param oldName     what 1.7.10 called it
     * @param englishName what the original calls it in tooltips
     */
    public record Kind(String oldName, String englishName, ResourceKey<LootTable> table) {
        /** Below which its name is in language files. */
        public String translationKey() {
            return nameOf(table);
        }
    }

    /** In the original order. */
    public static final List<Kind> VANILLA = List.of(
            new Kind("dungeonChest", "*Dungeon*", BuiltInLootTables.SIMPLE_DUNGEON),
            new Kind("villageBlacksmith", "*Blacksmith*", BuiltInLootTables.VILLAGE_WEAPONSMITH),
            new Kind("mineshaftCorridor", "+Mineshaft+", BuiltInLootTables.ABANDONED_MINESHAFT),
            new Kind("strongholdLibrary", "+Library+", BuiltInLootTables.STRONGHOLD_LIBRARY),
            new Kind("strongholdCrossing", "+Storage+", BuiltInLootTables.STRONGHOLD_CROSSING),
            new Kind("strongholdCorridor", "-Corridor-", BuiltInLootTables.STRONGHOLD_CORRIDOR),
            new Kind("pyramidDesertyChest", "*Desert Pyramid*", BuiltInLootTables.DESERT_PYRAMID),
            new Kind("pyramidJungleChest", "*Jungle Temple*", BuiltInLootTables.JUNGLE_TEMPLE),
            new Kind("pyramidJungleDispenser", "-Dispenser-", BuiltInLootTables.JUNGLE_TEMPLE_DISPENSER),
            new Kind("bonusChest", "-Bonus Chest-", BuiltInLootTables.SPAWN_BONUS_CHEST));

    /** The original's own kinds, in its order, such as {@code gt.gems} as {@code gregtech:chests/gems}. */
    public static final List<Kind> OWN = OldChests.order().stream().map(OldChests::named).flatMap(Optional::stream).filter(OldChests.Kind::isOwn)
            .map(kind -> new Kind(kind.name(), kind.englishName(), ResourceKey.create(Registries.LOOT_TABLE,
                    GregTech.id("chests/" + kind.name().substring(OWN_PREFIX.length()))))).toList();
    public static final List<Kind> ALL = Stream.concat(VANILLA.stream(), OWN.stream()).toList();
    private static final Map<String, Kind> BY_OLD_NAME = ALL.stream().collect(Collectors.toUnmodifiableMap(Kind::oldName, kind -> kind));
    private static final Set<ResourceKey<LootTable>> TABLES = ALL.stream().map(Kind::table).collect(Collectors.toUnmodifiableSet());

    private DungeonLoot() {}

    public static String nameOf(ResourceKey<LootTable> table) {
        return "loot." + table.location().getNamespace() + "." + table.location().getPath().replace('/', '.');
    }

    /** What one chest contains. */
    public static List<ItemStack> roll(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table, long seed) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        LootTable found = level.getServer().reloadableRegistries().getLootTable(table);
        List<ItemStack> items = new ArrayList<>(seed == 0 ? found.getRandomItems(params, level.random) : found.getRandomItems(params, seed));
        items.removeIf(ItemStack::isEmpty);
        return items;
    }

    /**
     * A single stack out of a chest, as safes, bags and crates have. Each stack of a chest was picked by itself, so any of
     * them is as good as picking one. Some tables have nothing every now and then, so this tries again.
     */
    public static ItemStack rollOne(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table) {
        for (int i = 0; i < TRIES; i++) {
            List<ItemStack> items = roll(level, pos, table, 0);
            if (!items.isEmpty()) return items.get(level.random.nextInt(items.size()));
        }
        return ItemStack.EMPTY;
    }

    /**
     * What one side of a bookshelf of the original's dungeons gets, by slot of that side: a roll of a kind of treasure
     * into 14 slots, and for each of those a random slot of the shelf, if nothing went there before. Books go there one
     * each, and everything else, empty slots as well, becomes a plain book. See {@code MultiTileEntityBookShelf}.
     *
     * @param isBook what the shelf takes as it is
     */
    public static Map<Integer, ItemStack> shelfSide(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table, Predicate<ItemStack> isBook) {
        List<ItemStack> rolled = new ArrayList<>(OldChestSlots.withSlots(SHELF_SIDE, () -> roll(level, pos, table, 0)));
        while (rolled.size() < SHELF_SIDE) rolled.add(ItemStack.EMPTY);
        // Where they landed among the 14 does not matter, only in which order they are handed out.
        Util.shuffle(rolled, level.random);
        Map<Integer, ItemStack> side = new TreeMap<>();
        for (ItemStack stack : rolled) {
            side.putIfAbsent(level.random.nextInt(SHELF_SIDE), !stack.isEmpty() && isBook.test(stack) ? stack.copyWithCount(1) : new ItemStack(Items.BOOK));
        }
        return side;
    }

    /** A single stack of any treasure. */
    public static ItemStack rollAny(ServerLevel level, BlockPos pos) {
        return rollOne(level, pos, VANILLA.get(level.random.nextInt(VANILLA.size())).table());
    }

    /** By what 1.7.10 called them, vanilla's and the original's own. */
    public static Map<String, Kind> byOldName() {
        return BY_OLD_NAME;
    }

    /** Whether a table rolls like a chest of 1.7.10. */
    public static boolean isOld(ResourceLocation table) {
        return TABLES.contains(ResourceKey.create(Registries.LOOT_TABLE, table));
    }
}
