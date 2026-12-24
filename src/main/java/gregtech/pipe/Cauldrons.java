package gregtech.pipe;

import gregtech.pipe.flow.PipeTank;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.wrappers.CauldronWrapper;

/**
 * Fills cauldrons with water by thirds, as the original does. NeoForge can fill them as well, but only as a whole and
 * also with lava.
 */
final class Cauldrons {
    static final int ONE_THIRD = 334;
    /** What it takes to raise the water by this many levels. The index is the number of levels. */
    private static final int[] COSTS = {0, ONE_THIRD, 667, 1000};

    private Cauldrons() {}

    /** Whether water can be in it. A cauldron of lava or powder snow is something else. */
    static boolean isCauldron(BlockState state) {
        return state.is(Blocks.CAULDRON) || state.is(Blocks.WATER_CAULDRON);
    }

    /** Whether tanks are NeoForge's view of a cauldron. */
    static boolean isAccess(IFluidHandler tanks) {
        return tanks instanceof CauldronWrapper;
    }

    /** Pours in as much water as fits, and returns how much that was. */
    static long fill(Level level, BlockPos pos, PipeTank<FluidKind> source) {
        if (source.isEmpty() || !source.content().isWater() || source.amount() < ONE_THIRD) return 0;
        BlockState state = level.getBlockState(pos);
        if (!isCauldron(state)) return 0;
        int filled = state.is(Blocks.WATER_CAULDRON) ? state.getValue(LayeredCauldronBlock.LEVEL) : 0;
        for (int added = LayeredCauldronBlock.MAX_FILL_LEVEL - filled; added > 0; added--) {
            if (source.amount() < COSTS[added]) continue;
            level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState()
                    .setValue(LayeredCauldronBlock.LEVEL, filled + added));
            return source.remove(COSTS[added]);
        }
        return 0;
    }
}
