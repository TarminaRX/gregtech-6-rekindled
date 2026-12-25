package gregtech.bee;

import java.util.stream.IntStream;

/**
 * The slots of a bumbliary and how it differs from the other one.
 *
 * @param slots       how many there are
 * @param royal       where the princess goes, who becomes the queen
 * @param drone       where drones for her go
 * @param drones      where bees move that have hatched
 * @param range       how far the bees fly for flowers
 * @param stingRange  how far they fly to sting, from the edges of the block
 * @param outOf       what the chance for a comb is compared with
 * @param disturbance how long a princess waits after somebody was here, in ticks
 * @param keepsRest   whether a longer rest than usual goes on when nobody lives here
 * @param automatic   what pipes may take out
 */
public record HiveLayout(int slots, int columns, int royal, int drone, int[] combs, int[] drones, int[] dead, int range, int stingRange, int outOf,
                         int disturbance, boolean keepsRest, int[] automatic) {
    public static final HiveLayout SIMPLE = new HiveLayout(36, 9, 13, 22, new int[] {0, 1, 2, 6, 7, 8, 9, 10, 11, 15, 16, 17, 18, 19, 20, 24, 25, 26},
            new int[] {3, 4, 5, 12, 14, 21, 23}, IntStream.range(27, 36).toArray(), 3, 4, 10_000, 6000, false, IntStream.range(27, 36).toArray());
    /** Slot 11 is for both combs and bees, as in the original, and pipes may take either from it. */
    public static final HiveLayout ADVANCED = new HiveLayout(20, 5, 7, 12, new int[] {0, 4, 5, 9, 10, 11, 14},
            new int[] {1, 2, 3, 6, 8, 11, 13}, IntStream.range(15, 20).toArray(), 1, 2, 20_000, 1200, true,
            new int[] {0, 4, 5, 9, 10, 11, 14, 15, 16, 17, 18, 19});

    public boolean isAutomatic(int slot) {
        return IntStream.of(automatic).anyMatch(candidate -> candidate == slot);
    }

    /** Whether only somebody with a scoop can take something out of a slot. */
    public boolean needsScoop(int slot) {
        return slot == royal || slot == drone || IntStream.of(drones).anyMatch(candidate -> candidate == slot);
    }
}
