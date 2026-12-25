package gregtech.machine.multiblock.structure;

import java.util.List;

/** All places between two corners, which belong to it. The coordinates are those of a {@link gregtech.machine.multiblock.Structure}. */
public record Box(int minRight, int minUp, int minBack, int maxRight, int maxUp, int maxBack) {
    interface Visitor {
        void visit(int right, int up, int back);
    }

    /** Standing upright, as wide as deep. {@code middle} is how far its middle is behind the main block. */
    static Box upright(int radius, int middle, int bottom, int top) {
        return new Box(-radius, bottom, middle - radius, radius, top, middle + radius);
    }

    /** Leads away from the main block, which is in the middle of its front. That can also be up or down. */
    static Box behind(Front front, int radius, int length) {
        return switch (front) {
            case DOWN -> upright(radius, 0, 0, length - 1);
            case UP -> upright(radius, 0, 1 - length, 0);
            default -> new Box(-radius, -radius, 0, radius, radius, length - 1);
        };
    }

    /**
     * The places that belong to a formed machine, as {@code isInsideStructure} of the original says. A few machines claim
     * more than they are built of. A lightning rod has one more box for its rods, see {@link #lightningRod}.
     */
    public static Box of(int mainBlock, Front front) {
        return switch (mainBlock) {
            case 17000 -> behind(front, 1, 3);
            case 17100, 17102, 17103 -> upright(1, 1, 0, 1);
            case 17101, 17111 -> upright(1, 1, -1, 7);
            case 17104, 17105 -> upright(2, 2, 0, 1);
            case 17106, 17110, 17112 -> upright(1, 1, 0, 2);
            case 17107 -> new Box(-1, 0, 0, 1, 2, 6);
            case 17108, 17109, 17114 -> upright(2, 2, 0, 2);
            case 17113 -> upright(2, 2, -1, 1);
            case 17197 -> upright(1, 0, 0, 1);
            case 17198 -> upright(9, 2, -2, 3); // One layer more than there is.
            case 17199 -> upright(2, 2, 0, 6); // One layer more than there is.
            case 17201, 17202, 17203, 17204, 17205 -> upright(1, 1, -1, 2);
            case 17211, 17212, 17213, 17214, 17221, 17222, 17223, 17224, 17231, 17232, 17233, 17234 -> behind(front, 1, 4);
            case 17302, 17303, 17304, 17305, 17306, 17307, 17309, 17312 -> upright(1, 0, 0, 2);
            case 17996 -> upright(2, 0, 0, 8); // Also the corners, and one layer more than there is.
            case 17997 -> behind(front, 2, 5);
            case 17998 -> upright(1, 0, 0, 4);
            case 17999 -> upright(1, 0, -5, 0); // Also the bedrock below.
            default -> {
                if (Structures.isSmallTank(mainBlock)) yield behind(front, 1, 3);
                if (Structures.isLargeTank(mainBlock)) yield behind(front, 2, 5);
                throw Structures.unknown(mainBlock);
            }
        };
    }

    /** The places of a lightning rod with this many rods on top. */
    public static List<Box> lightningRod(int rods) {
        Box base = of(17998, Front.DOWN);
        return rods == 0 ? List.of(base) : List.of(base, upright(0, 0, 5, 4 + rods));
    }

    public boolean contains(int right, int up, int back) {
        return right >= minRight && right <= maxRight && up >= minUp && up <= maxUp && back >= minBack && back <= maxBack;
    }

    void forEach(Visitor visitor) {
        for (int up = minUp; up <= maxUp; up++)
            for (int back = minBack; back <= maxBack; back++)
                for (int right = minRight; right <= maxRight; right++) visitor.visit(right, up, back);
    }
}
