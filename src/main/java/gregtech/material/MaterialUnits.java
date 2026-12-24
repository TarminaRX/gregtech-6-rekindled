package gregtech.material;

/**
 * The unit in which GregTech measures how much of a {@link Material} something contains.
 *
 * <p>One {@link #UNIT} is the content of one ingot, dust or gem. The number looks odd because it divides evenly by
 * everything the recipes need (2 to 16, 18, 20, 72, 144, 1000 and more). Recipe balance depends on it: never change it.
 */
public final class MaterialUnits {
    public static final long UNIT = 648_648_000L;

    /** The volume, in millibuckets, that one unit of a molten metal takes up. */
    public static final int MILLIBUCKETS_PER_MOLTEN_UNIT = 144;

    public enum Rounding { DOWN, UP }

    private MaterialUnits() {}

    /**
     * Converts an amount between two scales, such as from units to millibuckets.
     *
     * <p>Edge cases match the original mod: a target scale of 0 gives 0, an original scale of 0 leaves the amount
     * unchanged, and results never go below 0.
     *
     * @throws ArithmeticException if the result does not fit, where the original would have silently overflowed
     */
    public static long convert(long amount, long fromScale, long toScale, Rounding rounding) {
        if (toScale == 0) return 0;
        if (fromScale == toScale || fromScale == 0) return amount;

        long commonDivisor = greatestCommonDivisor(fromScale, toScale);
        long divisor = fromScale / commonDivisor;
        long scaled = Math.multiplyExact(amount, toScale / commonDivisor);
        long roundUp = rounding == Rounding.UP && scaled % divisor > 0 ? 1 : 0;
        return Math.max(0, scaled / divisor + roundUp);
    }

    private static long greatestCommonDivisor(long a, long b) {
        while (b != 0) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return Math.abs(a);
    }
}
