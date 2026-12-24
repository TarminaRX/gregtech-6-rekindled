package gregtech.machine.burningbox;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Sets the surroundings of a burning box on fire. */
final class FireSpreader {
    private static final int RANGE = 3;

    private FireSpreader() {}

    /** Lights one random spot nearby, if it can burn. Reaches one block down and three up. */
    static void lightRandomSpot(Level level, BlockPos box) {
        RandomSource random = level.random;
        light(level, box.offset(
                random.nextInt(2 * RANGE + 1) - RANGE,
                random.nextInt(2 + RANGE) - 1,
                random.nextInt(2 * RANGE + 1) - RANGE));
    }

    /** Lights a spot and everything directly around it that can burn. */
    static void lightAround(Level level, BlockPos center) {
        light(level, center);
        for (Direction side : Direction.values()) light(level, center.relative(side));
    }

    private static void light(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA)) return;
        boolean canBeReplaced = state.is(BlockTags.WOOL_CARPETS) || state.getCollisionShape(level, pos).isEmpty();
        if (canBeReplaced && (state.getFlammability(level, pos, Direction.UP) > 0 || touchesFuel(level, pos))) {
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        }
    }

    private static boolean touchesFuel(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos neighbourPos = pos.relative(side);
            BlockState neighbour = level.getBlockState(neighbourPos);
            // Chests cannot catch fire themselves, but the original lets fire start next to them.
            if (neighbour.is(Blocks.CHEST) || neighbour.is(Blocks.TRAPPED_CHEST)) return true;
            if (neighbour.getFlammability(level, neighbourPos, side.getOpposite()) > 0) return true;
        }
        return false;
    }
}
