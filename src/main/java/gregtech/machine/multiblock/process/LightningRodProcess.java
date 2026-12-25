package gregtech.machine.multiblock.process;

/**
 * Waits for lightning, and gives its electricity off until it is gone.
 *
 * <p>Only the <b>bottom</b> of the main block gives anything: up to {@value #MOST_PACKETS} packets of
 * {@value #VOLTAGE} EU per tick. If nobody takes any, one of them is lost. No part gives or takes anything.
 *
 * <p>The structure is five layers of 3x3 with the main block in the middle of the lowest one, and a rod of lightning rod
 * parts on top of the middle, from 5 blocks above the main block on. It may be of any length, also 0, and has to be
 * measured whenever the structure is checked.
 *
 * <p>All the numbers of the lightning are chances per tick.
 */
public final class LightningRodProcess {
    public interface Surroundings {
        /** @return how many of the packets the block below took */
        long emit(long size, long packets);

        boolean isThundering();

        /** Also true while it thunders. */
        boolean isRaining();

        /** @return a random number from 0 to {@code bound - 1} */
        int random(int bound);

        /**
         * @return how many others of the same level have a rod and are less than {@link #RIVAL_DISTANCE} away on both
         *         horizontal axes. Only those in loaded chunks count
         */
        int rivals();

        /** Whether there is nothing but air from this many blocks above the main block up to the top of the world. */
        boolean isOpenAbove(int blocksAboveMain);

        /** Lightning strikes this many blocks above the main block. */
        void strike(int blocksAboveMain);
    }

    public static final long VOLTAGE = 32_768;
    public static final int MOST_PACKETS = 16;
    public static final int RIVAL_DISTANCE = 256;
    /** Where the rod begins, above the main block. */
    public static final int ROD_START = 5;
    /** Longer rods are not hit more often. */
    public static final int LONGEST_USEFUL_ROD = 100;

    private static final int LOWEST_TIP = 100;
    private static final int STRIKE_ODDS = 1_000_000;
    private static final int RAIN_ODDS = 10;
    private static final int TICKS_BETWEEN_CHECKS = 1_200;
    private static final int CHECK_TICK = 300;

    private final long capacity;
    private long energy;

    /** @param capacity what a stroke of lightning gives, "gt.capacity" */
    public LightningRodProcess(long capacity) {
        this.capacity = capacity;
    }

    public void load(long energy) {
        this.energy = energy;
    }

    public long energy() {
        return energy;
    }

    public long capacity() {
        return capacity;
    }

    /**
     * Whether the structure has to be measured again, even if nothing seems to have changed. New pieces of the rod do
     * not tell the main block.
     *
     * @param ticks age of the main block, since it was loaded
     */
    public static boolean needsNewCheck(int rodLength, long ticks, boolean raining) {
        return rodLength < LONGEST_USEFUL_ROD && ticks % TICKS_BETWEEN_CHECKS == CHECK_TICK && raining;
    }

    /**
     * @param complete  whether the structure is complete. If not, all energy is lost
     * @param mainY     height of the main block. This is the original's scale, where the world begins at 0
     * @param rodLength number of parts in the rod
     */
    public void tick(boolean complete, int mainY, int rodLength, Surroundings surroundings) {
        if (!complete) {
            energy = 0;
        } else if (energy >= VOLTAGE) {
            // The last of it may be more than there was.
            energy -= Math.max(1, surroundings.emit(VOLTAGE, MOST_PACKETS)) * VOLTAGE;
        } else {
            energy = 0;
            if (isHit(mainY, rodLength, surroundings)) {
                surroundings.strike(ROD_START - 1 + rodLength);
                energy = capacity;
            }
        }
    }

    private static boolean isHit(int mainY, int rodLength, Surroundings surroundings) {
        if (rodLength <= 0 || mainY + rodLength < LOWEST_TIP) return false;
        if (surroundings.random(STRIKE_ODDS) >= Math.min(LONGEST_USEFUL_ROD, rodLength)) return false;
        boolean goodWeather = surroundings.isThundering() || surroundings.isRaining() && surroundings.random(RAIN_ODDS) == 0;
        return goodWeather && surroundings.random(1 + surroundings.rivals()) == 0 && surroundings.isOpenAbove(ROD_START + rodLength);
    }
}
