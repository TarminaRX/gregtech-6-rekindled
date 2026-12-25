package gregtech.loot;

import gregtech.config.GTConfig;
import gregtech.material.ReferenceDataLoader;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Every kind of chest of the original after it has loaded, from {@code reference/loot.json}. */
public final class OldChests {
    private static final String FILE = "loot.json";

    /** An item as the original knew it. */
    public record OldStack(String item, int meta, @Nullable String nbt, @Nullable String prefix, @Nullable String material) {}

    /**
     * One of the things that a roll picks from.
     *
     * @param min        fewest items it gives
     * @param max        most items it gives
     * @param stackSize  how many the original stacked
     * @param randomized whether it was a different one each time, as enchanted books are
     */
    public record Entry(int weight, int min, int max, int stackSize, boolean randomized, OldStack item) {}

    /**
     * A kind of treasure.
     *
     * @param min             fewest stacks a chest of it gets
     * @param max             one more than the most stacks, which the original never reached
     * @param replacedByChest the chest of the original that took the place of the vanilla one in structures
     */
    public record Kind(String name, @Nullable String englishName, int min, int max, @Nullable Integer replacedByChest, List<Entry> entries) {
        public int fewestRolls() {
            return min;
        }

        public int mostRolls() {
            return max > min ? max - 1 : min;
        }

        public boolean isOwn() {
            return name.startsWith("gt.");
        }
    }

    private record Name(String name) {}

    /** What IncreaseDungeonLoot adds to the fewest and the most stacks of each chest. */
    private static final Map<String, int[]> INCREASES = Map.of("bonusChest", new int[] {4, 8}, "dungeonChest", new int[] {6, 12},
            "pyramidDesertyChest", new int[] {4, 8}, "pyramidJungleChest", new int[] {8, 16}, "pyramidJungleDispenser", new int[] {1, 2},
            "mineshaftCorridor", new int[] {2, 4}, "villageBlacksmith", new int[] {6, 12}, "strongholdCrossing", new int[] {4, 8},
            "strongholdCorridor", new int[] {3, 6}, "strongholdLibrary", new int[] {8, 16});
    private static final Map<String, Kind> KINDS = load();
    private static final List<String> ORDER = loadOrder();

    private OldChests() {}

    /** By the name in the original, sorted by it. */
    public static Map<String, Kind> all() {
        return KINDS;
    }

    public static Optional<Kind> named(String name) {
        return Optional.ofNullable(KINDS.get(name));
    }

    /** The names in the order in which the original lists them, vanilla's first. */
    public static List<String> order() {
        return ORDER;
    }

    private static Map<String, Kind> load() {
        Map<String, Kind> kinds = new LinkedHashMap<>();
        ReferenceDataLoader.readEach(FILE, "kinds", Kind.class, kind -> kinds.put(kind.name(), withSettings(kind)));
        return Collections.unmodifiableMap(kinds);
    }

    /** The export has the larger chests of the setting IncreaseDungeonLoot. Without it they get as many stacks as in vanilla. */
    static Kind withSettings(Kind kind) {
        int[] increase = INCREASES.get(kind.name());
        if (increase == null || GTConfig.Startup.INCREASE_DUNGEON_LOOT.get()) return kind;
        return new Kind(kind.name(), kind.englishName(), kind.min() - increase[0], kind.max() - increase[1], kind.replacedByChest(), kind.entries());
    }

    private static List<String> loadOrder() {
        List<String> names = new ArrayList<>();
        ReferenceDataLoader.readEach(FILE, "lootTables", Name.class, name -> names.add(name.name()));
        return List.copyOf(names);
    }
}
