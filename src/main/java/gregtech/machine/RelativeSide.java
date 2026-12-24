package gregtech.machine;

import net.minecraft.core.Direction;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * A side of a machine as seen by someone looking at its front. The order matches the numbers in the exported data.
 *
 * <p>Machines only ever face horizontally.
 */
public enum RelativeSide {
    BOTTOM, TOP, LEFT, FRONT, RIGHT, BACK;

    /** Reads a bit mask of the original, such as 1 for the bottom or 4 for the left. */
    public static Set<RelativeSide> fromMask(int mask) {
        EnumSet<RelativeSide> sides = EnumSet.noneOf(RelativeSide.class);
        for (RelativeSide side : values()) {
            if ((mask & 1 << side.ordinal()) != 0) sides.add(side);
        }
        return Collections.unmodifiableSet(sides);
    }

    public static RelativeSide of(Direction facing, Direction side) {
        return Arrays.stream(values()).filter(candidate -> candidate.toDirection(facing) == side).findFirst().orElseThrow();
    }

    public Direction toDirection(Direction facing) {
        return switch (this) {
            case BOTTOM -> Direction.DOWN;
            case TOP -> Direction.UP;
            case LEFT -> facing.getClockWise();
            case FRONT -> facing;
            case RIGHT -> facing.getCounterClockWise();
            case BACK -> facing.getOpposite();
        };
    }
}
