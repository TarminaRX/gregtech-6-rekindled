package gregtech.machine.steam;

/**
 * The tick of a boiler of any size, from water to steam, around a {@link BoilerProcess}. Free of Minecraft classes. It
 * lets boilers of other packages use the same arithmetic.
 */
public abstract class BoilerCycle {
    /** What boilers of all sizes ask of the world around them. */
    public interface Surroundings {
        /** How much water there is. The boiler does not store it, because there are several kinds of it. */
        long water();

        /** Water has boiled away. It is never more than there is. */
        void useWater(long amount);

        /** Whether the water, if there is any left, is not distilled. */
        boolean leavesLimescale();

        /** @return a random number from 0 to {@code bound - 1} */
        int random(int bound);
    }

    private static final int LIMESCALE_CHANCE = 10;

    private final BoilerProcess process;

    protected BoilerCycle(long output) {
        process = new BoilerProcess(output);
    }

    /** For looking at its heat, steam, efficiency, gauge and limits, and for adding heat. */
    public final BoilerProcess process() {
        return process;
    }

    public final void load(long heat, long steam, int efficiency) {
        process.load(heat, steam, efficiency);
    }

    /** Steam that a pipe pulls out, or a plunger. */
    public final void removeSteam(long amount) {
        process.removeSteam(amount);
    }

    /** Boils water and cools down. What happens to the steam is up to the kind of boiler. */
    protected final void boilAndCool(Surroundings surroundings) {
        long boiling = process.boilingWater(surroundings.water());
        if (boiling > 0) {
            surroundings.useWater(boiling);
            if (surroundings.random(LIMESCALE_CHANCE) == 0 && surroundings.leavesLimescale()) process.addLimescale(boiling);
            process.boil(boiling);
        }
        process.coolDown();
    }

    protected final long steamToEmit() {
        return process.steamToEmit();
    }

    /** Whether there is too much heat or steam in it. */
    public final boolean bursts() {
        return process.bursts();
    }

    /** Whether it bursts if somebody takes away the block, or an explosion does. */
    public final boolean isDangerousToRemove() {
        return process.isDangerousToRemove();
    }

    /** Whether it bursts if somebody wants to scrape it clean with a chisel. There has to be limescale in it. */
    public final boolean isDangerousToOpen() {
        return process.isDangerousToOpen();
    }

    /** The heat damage to whoever opens it, or 0. */
    public final float burn() {
        return process.burn();
    }

    /** Opens it with a chisel. All heat and steam is lost, but no water. @return how much limescale there was */
    public final long removeLimescale() {
        return process.removeLimescale();
    }
}
