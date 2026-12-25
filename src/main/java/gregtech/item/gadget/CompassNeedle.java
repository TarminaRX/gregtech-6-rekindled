package gregtech.item.gadget;

/** Which of the 16 pictures of a needle shows the way. The first points up, and they go on counterclockwise. */
public final class CompassNeedle {
    public static final int PICTURES = 16;
    private static final int CIRCLE = 360;
    /** How long a needle rests before it trembles again, by the square of the distance in blocks below which it does so. */
    private static final int[][] TREMBLING = {{4, 1}, {16, 2}, {256, 3}, {1024, 4}, {4096, 5}, {16_384, 10}, {65_536, 20}};

    private CompassNeedle() {}

    /** Has the same number from 0 to 2 for as long as the step is the same. */
    @FunctionalInterface
    public interface StepRandom {
        int at(long step);
    }

    /** To the north, for somebody who looks in a direction. A yaw of 0 is the south, and one of 90 the west. */
    public static int north(float yaw) {
        return picture(CIRCLE / 2 + yaw);
    }

    /** The direction that somebody looks in, as on a map with the north on top. */
    public static int facing(float yaw) {
        return picture(CIRCLE / 2 - yaw);
    }

    /** To a place that is so far away in both directions. */
    public static int to(double x, double z, float yaw) {
        return picture(CIRCLE / 4 + yaw - Math.toDegrees(Math.atan2(z, x)));
    }

    /** What a needle does that has no place to point to. */
    public static int spinning(long time) {
        return (int) Math.floorMod(time, (long) PICTURES);
    }

    /**
     * To a place, but it trembles the more, the closer that is, and spins if it is right here.
     *
     * @param distance the square of the distance between the two blocks
     */
    public static int nervous(double x, double z, long distance, float yaw, long time, StepRandom random) {
        if (distance < 1) return spinning(time);
        for (int[] step : TREMBLING) {
            if (distance >= step[0]) continue;
            int shift = time % step[1] == 0 ? random.at(time / step[1]) - 1 : 0;
            return Math.floorMod(to(x, z, yaw) + shift, PICTURES);
        }
        return to(x, z, yaw);
    }

    private static int picture(double degrees) {
        return (int) Math.floorMod((long) Math.floor(0.5 + degrees * PICTURES / CIRCLE), (long) PICTURES);
    }
}
