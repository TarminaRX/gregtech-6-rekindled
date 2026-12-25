package gregtech.loot;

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
        ReferenceDataLoader.readEach(FILE, "kinds", Kind.class, kind -> kinds.put(kind.name(), kind));
        return Collections.unmodifiableMap(kinds);
    }

    private static List<String> loadOrder() {
        List<String> names = new ArrayList<>();
        ReferenceDataLoader.readEach(FILE, "lootTables", Name.class, name -> names.add(name.name()));
        return List.copyOf(names);
    }
}
