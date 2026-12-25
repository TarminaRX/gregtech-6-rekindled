package gregtech.machine.crucible;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Splashes something so hot around that one in three fires needs nothing to burn, as far as a crucible of any size reaches. */
final class SplashedFire {
    private SplashedFire() {}

    /** Reaches one block down, and {@code range} blocks in all other directions. */
    static void light(Level level, BlockPos center, int range, long fires) {
        RandomSource random = level.random;
        for (long i = 0; i < fires; i++) {
            BlockPos spot = center.offset(random.nextInt(2 * range + 1) - range, random.nextInt(2 + range) - 1, random.nextInt(2 * range + 1) - range);
            light(level, spot, random.nextInt(3) != 0);
        }
    }

    private static void light(Level level, BlockPos pos, boolean needsFuel) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA)) return;
        boolean canBeReplaced = state.is(BlockTags.WOOL_CARPETS) || state.getCollisionShape(level, pos).isEmpty();
        if (canBeReplaced && (!needsFuel || state.getFlammability(level, pos, Direction.UP) > 0 || touchesFuel(level, pos))) {
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        }
    }

    private static boolean touchesFuel(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos neighbourPos = pos.relative(side);
            BlockState neighbour = level.getBlockState(neighbourPos);
            if (neighbour.is(Blocks.CHEST) || neighbour.is(Blocks.TRAPPED_CHEST)) return true;
            if (neighbour.getFlammability(level, neighbourPos, side.getOpposite()) > 0) return true;
        }
        return false;
    }
}
