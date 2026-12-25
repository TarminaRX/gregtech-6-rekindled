package gregtech.block.tree;

/** The leaves of every tree but the rubber tree, from the loops of {@code BlockTreeSaplingAB} and {@code BlockTreeSaplingCD}. */
final class Crowns {
    /** How fast a blue spruce gets wider, and how many layers it has below the tip. */
    private static final double SPRUCE_SLOPE = 0.2;
    private static final int SPRUCE_LAYERS = 14;

    private Crowns() {}

    static boolean maple(int x, int y, int z) {
        return switch (y) {
            case 1 -> Crown.isInside(x, z, 1);
            case 0, -1 -> Crown.isInside(x, z, 2);
            case -2, -3, -6 -> Crown.isInside(x, z, 3, 9);
            case -4, -5 -> Crown.isInside(x, z, 3);
            case -7 -> Crown.isInside(x, z, 2, 4);
            default -> false;
        };
    }

    /** Its branches hang down at the corners. */
    static boolean willow(int x, int y, int z) {
        return switch (y) {
            case 1 -> Crown.isInside(x, z, 3, 9);
            case 0 -> Crown.isInside(x, z, 3);
            case -1 -> Crown.isInside(x, z, 4, 10);
            case -2 -> Crown.isInside(x, z, 3, 9) || isHangingWillow(x, z);
            case -3, -4, -5 -> isHangingWillow(x, z);
            default -> false;
        };
    }

    private static boolean isHangingWillow(int x, int z) {
        return Crown.isInside(x, z, 4, 10) && Math.abs(x * z) > 6;
    }

    /** There is no leaf right above the trunk. */
    static boolean blueMahoe(int x, int y, int z) {
        return switch (y) {
            case 3 -> Crown.isInside(x, z, 1);
            case 0 -> (x != 0 || z != 0) && Crown.isInside(x, z, 2, 4);
            case 2, 1, -1 -> Crown.isInside(x, z, 2, 4);
            default -> false;
        };
    }

    static boolean hazel(int x, int y, int z) {
        return switch (y) {
            case 1 -> Crown.isInside(x, z, 1);
            case 0 -> Crown.isInside(x, z, 2, 4);
            case -1 -> Crown.isInside(x, z, 2);
            case -2 -> Crown.isInside(x, z, 3, 9);
            default -> false;
        };
    }

    /** Cinnamon and rainbowood. */
    static boolean round(int x, int y, int z) {
        return switch (y) {
            case 2, -4 -> Crown.isInside(x, z, 2);
            case 1, 0, -1, -2, -3 -> Crown.isInside(x, z, 3, 9);
            default -> false;
        };
    }

    /** Eight palm leaves that bend down. The diagonal ones are a block shorter. */
    static boolean coconut(int x, int y, int z) {
        int length = Math.max(Math.abs(x), Math.abs(z));
        boolean isStraight = x == 0 || z == 0;
        if (!isStraight && Math.abs(x) != Math.abs(z)) return false;
        int tip = isStraight ? 4 : 3;
        return switch (y) {
            case 0 -> length < tip;
            case -1 -> length == tip - 1 || length == tip;
            case -2 -> length == tip;
            default -> false;
        };
    }

    static boolean blueSpruce(int x, int y, int z) {
        if (x == 0 && z == 0) return y == 0 || y == 1;
        if (y == -1 && Math.abs(x) + Math.abs(z) == 1) return true;
        int layer = 1 - y;
        return layer >= 1 && layer <= SPRUCE_LAYERS && x * x + z * z < layer * layer * SPRUCE_SLOPE;
    }
}
