package gregtech.machine.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Treasure that only appears when somebody opens a chest. It comes from the loot tables of vanilla. */
public final class DungeonLoot {
    private static final int TRIES = 32;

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

    private DungeonLoot() {}

    public static String nameOf(ResourceKey<LootTable> table) {
        return "loot." + table.location().getNamespace() + "." + table.location().getPath().replace('/', '.');
    }

    /** What one chest contains. */
    static List<ItemStack> roll(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table, long seed) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.CHEST);
        LootTable found = level.getServer().reloadableRegistries().getLootTable(table);
        List<ItemStack> items = new ArrayList<>(seed == 0 ? found.getRandomItems(params, level.random) : found.getRandomItems(params, seed));
        items.removeIf(ItemStack::isEmpty);
        return items;
    }

    /** A single stack out of a chest. Some tables have nothing every now and then, so this tries again. */
    static ItemStack rollOne(ServerLevel level, BlockPos pos, ResourceKey<LootTable> table) {
        for (int i = 0; i < TRIES; i++) {
            List<ItemStack> items = roll(level, pos, table, 0);
            if (!items.isEmpty()) return items.get(level.random.nextInt(items.size()));
        }
        return ItemStack.EMPTY;
    }

    /** A single stack of any treasure. */
    public static ItemStack rollAny(ServerLevel level, BlockPos pos) {
        return rollOne(level, pos, VANILLA.get(level.random.nextInt(VANILLA.size())).table());
    }

    /** By what 1.7.10 called them. */
    public static Map<String, Kind> byOldName() {
        return VANILLA.stream().collect(Collectors.toMap(Kind::oldName, kind -> kind));
    }
}
