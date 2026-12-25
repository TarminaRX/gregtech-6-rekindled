package gregtech.block.tree;

/**
 * Where a tree has leaves. All places are relative to the first block above its trunk, so the topmost log is at y = -1.
 * The trunk itself does not have to be left out.
 */
@FunctionalInterface
interface Crown {
    /** The lowest and highest leaves of any tree, and the furthest to a side. */
    int LOWEST = -13;
    int HIGHEST = 3;
    int WIDEST = 6;

    boolean hasLeaves(int x, int y, int z);

    /** A square with corners cut off. */
    static boolean isInside(int x, int z, int radius, int cornerFrom) {
        return Math.abs(x) <= radius && Math.abs(z) <= radius && Math.abs(x * z) < cornerFrom;
    }

    static boolean isInside(int x, int z, int radius) {
        return Math.abs(x) <= radius && Math.abs(z) <= radius;
    }
}
