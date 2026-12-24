package gregtech.block.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Leaves of the original do not measure their distance to a log all the time. When a log or other leaves go away, the
 * ones around look for a log a few seconds later. See {@code BlockBaseTree.breakBlock}.
 */
final class LeavesDecay {
    private static final int SHORTEST_DELAY = 10;
    private static final int RANDOM_DELAY = 100;

    private LeavesDecay() {}

    /** @param up how far above the missing block leaves could have needed it */
    static void startAround(Level level, BlockPos pos, int side, int down, int up) {
        if (level.isClientSide || !level.isAreaLoaded(pos, side + 1)) return;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-side, -down, -side), pos.offset(side, up, side))) {
            BlockState state = level.getBlockState(near);
            if (state.getBlock() instanceof TreeLeavesBlock leaves && !state.getValue(TreeLeavesBlock.PERSISTENT)) {
                level.scheduleTick(near.immutable(), leaves, SHORTEST_DELAY + level.random.nextInt(RANDOM_DELAY));
            }
        }
    }
}
