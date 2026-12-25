package gregtech.machine.storage.shelf;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where an upright side of a block was clicked, as seen by somebody in front of it.
 *
 * @param x from 0 on the left to 16 on the right
 * @param y from 0 at the top to 16 at the bottom
 */
public record ClickedSide(double x, double y) {
    private static final double BLOCK = 16;
    private static final double LAST = 0.99;

    public static ClickedSide of(BlockHitResult hit) {
        return of(hit.getDirection(), hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos())));
    }

    /** @param where from 0 to 1 in each direction */
    public static ClickedSide of(Direction side, Vec3 where) {
        double x = switch (side) {
            case NORTH -> 1 - where.x;
            case WEST -> where.z;
            case EAST -> 1 - where.z;
            default -> where.x;
        };
        return new ClickedSide(Math.clamp(x, 0, LAST) * BLOCK, Math.clamp(1 - where.y, 0, LAST) * BLOCK);
    }

    /** Whether it is off the outermost pixels. */
    public boolean isInside() {
        return isWithin(1, 15, 1, 15);
    }

    public boolean isWithin(double fromX, double toX, double fromY, double toY) {
        return x >= fromX && x <= toX && y >= fromY && y <= toY;
    }
}
