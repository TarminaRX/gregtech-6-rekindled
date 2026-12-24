package gregtech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Sets the surroundings of hot machines on fire. */
public final class FireSpreader {
    private static final int RANGE = 3;

    private FireSpreader() {}

    /** Lights one random spot nearby, if it can burn. Reaches one block down and three up. */
    public static void lightRandomSpot(Level level, BlockPos machine) {
        light(level, randomSpot(level.random, machine), true);
    }

    /** Splashes something so hot around that one in three fires needs nothing to burn. */
    public static void lightFiercely(Level level, BlockPos machine, long fires) {
        for (long i = 0; i < fires; i++) {
            light(level, randomSpot(level.random, machine), level.random.nextInt(3) != 0);
        }
    }

    private static BlockPos randomSpot(RandomSource random, BlockPos machine) {
        return machine.offset(
                random.nextInt(2 * RANGE + 1) - RANGE,
                random.nextInt(2 + RANGE) - 1,
                random.nextInt(2 * RANGE + 1) - RANGE);
    }

    /** Lights a spot and everything directly around it that can burn. */
    public static void lightAround(Level level, BlockPos center) {
        light(level, center, true);
        for (Direction side : Direction.values()) light(level, center.relative(side), true);
    }

    /** Sets fire to all six sides of a block, even if there is nothing to burn. */
    public static void lightAllSides(Level level, BlockPos center) {
        for (Direction side : Direction.values()) light(level, center.relative(side), false);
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
            // Chests cannot catch fire themselves, but the original lets fire start next to them.
            if (neighbour.is(Blocks.CHEST) || neighbour.is(Blocks.TRAPPED_CHEST)) return true;
            if (neighbour.getFlammability(level, neighbourPos, side.getOpposite()) > 0) return true;
        }
        return false;
    }
}
