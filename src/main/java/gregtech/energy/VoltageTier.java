package gregtech.energy;

/** The original's steps of voltage. Each is four times the one before. */
public final class VoltageTier {
    private static final long LOWEST = 8;
    private static final int STEP_BITS = 2;
    private static final String[] NAMES = {
            "ULV", "LV", "MV", "HV", "EV", "IV", "LuV", "ZPM", "UV", "PUV1", "PUV2", "PUV3", "PUV4", "PUV5", "XV", "XV"};

    private VoltageTier() {}

    /** The first tier that is at least as high, or one more than there are if none is. */
    public static int atLeast(long size) {
        int tier = 0;
        while (tier < NAMES.length && Math.abs(size) > voltageOf(tier)) tier++;
        return tier;
    }

    /** The last tier that is not higher, or the lowest one. */
    public static int atMost(long size) {
        int tier = NAMES.length - 1;
        while (tier > 0 && Math.abs(size) < voltageOf(tier)) tier--;
        return tier;
    }

    /** Such as {@code LV}. */
    public static String nameOf(int tier) {
        return NAMES[tier];
    }

    private static long voltageOf(int tier) {
        return LOWEST << tier * STEP_BITS;
    }
}
