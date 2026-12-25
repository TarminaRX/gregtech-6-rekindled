package gregtech.bee;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/** Which kind the children of two bumblebees are, and how good a kind is at its work. */
public final class Breeding {
    private static final int[] MUTATION_CHANCES = {500, 500, 250, 25};
    private static final int[] PRODUCT_CHANCES = {2500, 5000, 7500, 10_000};
    /** What the highest kinds of two families have together. */
    private static final Map<BeeFamily, Map<BeeFamily, BeeFamily>> CROSSINGS = new EnumMap<>(BeeFamily.class);

    static {
        cross(BeeFamily.NORMAL, BeeFamily.WATER, BeeFamily.INDUSTRIAL);
        cross(BeeFamily.NORMAL, BeeFamily.ROCK, BeeFamily.CLAY);
        cross(BeeFamily.NORMAL, BeeFamily.SANDY, BeeFamily.ROYAL);
        cross(BeeFamily.WATER, BeeFamily.ROCK, BeeFamily.AMNESIC);
        cross(BeeFamily.NETHER, BeeFamily.END, BeeFamily.SATANIC);
        cross(BeeFamily.JUNGLE, BeeFamily.SANDY, BeeFamily.MILITARY);
        cross(BeeFamily.NETHER, BeeFamily.MILITARY, BeeFamily.PYRO);
        cross(BeeFamily.FROZEN, BeeFamily.MILITARY, BeeFamily.CRYO);
        cross(BeeFamily.END, BeeFamily.MILITARY, BeeFamily.AERO);
        cross(BeeFamily.ROCK, BeeFamily.MILITARY, BeeFamily.TERA);
    }

    private Breeding() {}

    private static void cross(BeeFamily one, BeeFamily other, BeeFamily child) {
        CROSSINGS.computeIfAbsent(one, family -> new EnumMap<>(BeeFamily.class)).put(other, child);
        CROSSINGS.computeIfAbsent(other, family -> new EnumMap<>(BeeFamily.class)).put(one, child);
    }

    /** A new family if there is one for these two, or else the kind of the first. */
    public static BeeKind combine(BeeKind first, BeeKind second) {
        BeeFamily child = first.isHighest() && second.isHighest() ? CROSSINGS.getOrDefault(first.family(), Map.of()).get(second.family()) : null;
        return child == null ? first : BeeKind.first(child);
    }

    /** How likely a child of two of the same kind is another one, out of 10000. */
    public static int mutationChance(BeeKind kind) {
        return MUTATION_CHANCES[kind.level()];
    }

    /** The next better kind, or sometimes a worse one. */
    public static BeeKind mutate(BeeKind kind, Random random) {
        if (kind.level() == 0) return kind.next(1);
        return kind.next(!kind.isHighest() && random.nextBoolean() ? 1 : -1);
    }

    /** How likely there is a comb when a queen works, out of 10000. */
    public static int productChance(BeeKind kind) {
        return PRODUCT_CHANCES[kind.level()];
    }
}
