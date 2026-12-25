package gregtech.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Pushes whoever stands on mossy cobblestone towards an abyss up to two blocks away. */
final class SlipperyMoss {
    private static final double SPEED = 0.15;
    /** The nearer edge comes first, then the one behind, then the same two blocks away. */
    private static final int[] DISTANCES = {1, -1, 2, -2};

    private SlipperyMoss() {}

    static void slide(Level level, BlockPos pos, Entity entity) {
        int towardsX = entity.getX() >= pos.getX() + 0.5 ? 1 : -1;
        int towardsZ = entity.getZ() >= pos.getZ() + 0.5 ? 1 : -1;
        Vec3 before = entity.getDeltaMovement();
        double x = before.x;
        double z = before.z;
        if (isSlow(x)) x = pushed(level, pos, towardsX, 0, x, towardsX);
        if (isSlow(z)) z = pushed(level, pos, 0, towardsZ, z, towardsZ);
        // Over the corners only if there is no way over an edge.
        for (int turn : new int[] {1, -1}) {
            if (!isSlow(x) || !isSlow(z)) break;
            // The second diagonal starts on the other side in the original.
            int cornerX = turn * towardsX;
            for (int distance : DISTANCES) {
                if (!isAbyss(level, pos.offset(distance * cornerX, 0, distance * towardsZ))) continue;
                x = Integer.signum(distance) * cornerX * SPEED;
                z = Integer.signum(distance) * towardsZ * SPEED;
                break;
            }
        }
        if (x != before.x || z != before.z) entity.setDeltaMovement(x, before.y, z);
    }

    private static double pushed(Level level, BlockPos pos, int stepX, int stepZ, double speed, int towards) {
        for (int distance : DISTANCES) {
            if (isAbyss(level, pos.offset(distance * stepX, 0, distance * stepZ))) return Integer.signum(distance) * towards * SPEED;
        }
        return speed;
    }

    private static boolean isSlow(double speed) {
        return Math.abs(speed) < SPEED;
    }

    /** Whether nothing holds anybody there or stands in the way. */
    private static boolean isAbyss(Level level, BlockPos pos) {
        if (level.isLoaded(pos) && level.getBlockState(pos).isSolidRender(level, pos)) return false;
        BlockPos above = pos.above();
        BlockState state = level.getBlockState(above);
        return !state.isSolidRender(level, above) && state.getCollisionShape(level, above).isEmpty();
    }
}
