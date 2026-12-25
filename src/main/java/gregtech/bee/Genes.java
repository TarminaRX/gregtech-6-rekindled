package gregtech.bee;

import java.util.Random;
import java.util.function.Function;

/**
 * What a bumblebee inherits. Princesses decide whether a hive works at all, because their genes are those of the queen.
 *
 * <p>All random numbers are drawn in the order of the original, so that the same seed gives the same bees.
 *
 * @param humidityMin    from 0, the rainfall of the biome
 * @param temperatureMin in Kelvin
 * @param offspring      how many drones a queen has
 * @param aggressiveness how likely it stings, out of 10000
 * @param workForce      how likely it works, out of 10000
 * @param lifeSpan       in ticks
 * @param insideActive   whether it can live without seeing the sky
 */
public record Genes(float humidityMin, float humidityMax, long temperatureMin, long temperatureMax, int offspring, int aggressiveness, int workForce,
                    int lifeSpan, boolean rainproof, boolean stormproof, boolean dayActive, boolean nightActive, boolean outsideActive, boolean insideActive) {
    public static final int CERTAIN = 10_000;
    private static final float DRY = 0.01F;
    private static final int LEAST_AGGRESSION = 100;
    private static final int MOST_OFFSPRING = 64;
    private static final int SHORTEST_LIFE = 1200;
    private static final int LONGEST_LIFE = 144_000;
    private static final float TOLERANCE = 0.10F;
    private static final int WARMTH_TOLERANCE = 15;
    /** The climate of plains, where bees without genes are from. */
    private static final Home PLAINS = new Home(286, 0.4F, true, true, false);

    /**
     * Where a wild one comes from.
     *
     * @param day whether it is used to work by day. If it is used to neither, it does both
     */
    public record Home(long temperature, float rainfall, boolean sky, boolean day, boolean night) {}

    public Genes {
        humidityMin = humidityMin < DRY ? 0 : humidityMin;
        humidityMax = Math.max(DRY, humidityMax);
        offspring = Math.clamp(offspring, 1, MOST_OFFSPRING);
        aggressiveness = Math.clamp(aggressiveness, LEAST_AGGRESSION, CERTAIN);
        workForce = Math.clamp(workForce, 1, CERTAIN);
        lifeSpan = Math.clamp(lifeSpan, SHORTEST_LIFE, LONGEST_LIFE);
    }

    public static Genes wild(Home home, Random random) {
        float humidityMin = home.rainfall - TOLERANCE - random.nextInt(41) / 100.0F;
        float humidityMax = home.rainfall + TOLERANCE + random.nextInt(41) / 100.0F;
        long temperatureMin = home.temperature - WARMTH_TOLERANCE - random.nextInt(31);
        long temperatureMax = home.temperature + WARMTH_TOLERANCE + random.nextInt(31);
        int offspring = 1 + random.nextInt(4);
        int workForce = 1 + random.nextInt(CERTAIN);
        int aggressiveness = LEAST_AGGRESSION + random.nextInt(CERTAIN - LEAST_AGGRESSION + 1);
        int lifeSpan = SHORTEST_LIFE + random.nextInt(LONGEST_LIFE - SHORTEST_LIFE + 1);
        boolean rainproof = home.sky && random.nextInt(CERTAIN) < home.rainfall * CERTAIN;
        boolean stormproof = home.sky && random.nextInt(2 * CERTAIN) < home.rainfall * CERTAIN;
        return new Genes(humidityMin, humidityMax, temperatureMin, temperatureMax, offspring, aggressiveness, workForce, lifeSpan,
                rainproof, stormproof, home.day || !home.night, home.night || !home.day, home.sky, !home.sky);
    }

    /** What a bee gets that never had any, such as one from the creative inventory. */
    public static Genes ofAnybody(Random random) {
        return wild(PLAINS, random);
    }

    /** Takes each gene from either parent. */
    public static Genes child(Genes mother, Genes father, Random random) {
        Inheritance from = new Inheritance(mother, father, random);
        float humidityMin = from.either(Genes::humidityMin);
        float humidityMax = from.either(Genes::humidityMax);
        int offspring = from.either(Genes::offspring);
        int workForce = from.either(Genes::workForce);
        int aggressiveness = from.either(Genes::aggressiveness);
        int lifeSpan = from.either(Genes::lifeSpan);
        long temperatureMin = from.either(Genes::temperatureMin);
        long temperatureMax = from.either(Genes::temperatureMax);
        boolean rainproof = from.either(Genes::rainproof);
        boolean stormproof = from.either(Genes::stormproof);
        boolean nightActive = from.either(Genes::nightActive);
        boolean dayActive = from.either(Genes::dayActive) || !nightActive;
        boolean insideActive = from.either(Genes::insideActive);
        boolean outsideActive = from.either(Genes::outsideActive) || !insideActive;
        return new Genes(humidityMin, humidityMax, temperatureMin, temperatureMax, offspring, aggressiveness, workForce, lifeSpan,
                rainproof, stormproof, dayActive, nightActive, outsideActive, insideActive);
    }

    private record Inheritance(Genes mother, Genes father, Random random) {
        <T> T either(Function<Genes, T> gene) {
            return gene.apply(random.nextBoolean() ? mother : father);
        }
    }

    /** Whether it survives in a place. */
    public boolean endures(long temperature, float humidity, boolean seesSky) {
        return isBetween(temperatureMin, temperatureMax, temperature) && isBetween(humidityMin, humidityMax, humidity)
                && (seesSky ? outsideActive : insideActive);
    }

    /** Parents from different places can leave limits that are the wrong way round, which still count. */
    private static boolean isBetween(double limit, double other, double number) {
        return Math.min(limit, other) <= number && number <= Math.max(limit, other);
    }
}
