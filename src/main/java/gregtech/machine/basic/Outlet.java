package gregtech.machine.basic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** A place where a machine reaches out of itself, to give something away or to fetch it: a block, and the side of it. */
public record Outlet(BlockPos from, Direction direction) {
    /** The block that is served. */
    public BlockPos target() {
        return from.relative(direction);
    }

    /** The side of that block which faces the machine. */
    public Direction targetSide() {
        return direction.getOpposite();
    }
}
