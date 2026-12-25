package gregtech.machine.multiblock.structure;

/** Where the front of a main block points. In the order of the original's side numbers, and of Minecraft's directions. */
public enum Front {
    DOWN(0, 1), UP(0, 1), NORTH(0, 1), SOUTH(0, -1), WEST(1, 0), EAST(-1, 0);

    private final int backX;
    private final int backZ;

    Front(int backX, int backZ) {
        this.backX = backX;
        this.backZ = backZ;
    }

    public boolean isVertical() {
        return this == DOWN || this == UP;
    }

    /** How far east of the main block a place of a {@link gregtech.machine.multiblock.Structure} is. */
    public int x(int right, int back) {
        return right * rightX() + back * backX;
    }

    /** How far south of the main block a place is. */
    public int z(int right, int back) {
        return right * rightZ() + back * backZ;
    }

    /** The way back from {@link #x} and {@link #z}. */
    public int right(int x, int z) {
        return x * rightX() + z * rightZ();
    }

    public int back(int x, int z) {
        return x * backX + z * backZ;
    }

    private int rightX() {
        return isVertical() ? 1 : -backZ;
    }

    private int rightZ() {
        return isVertical() ? 0 : backX;
    }
}
