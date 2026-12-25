package gregtech.machine.tank.small;

import gregtech.fluid.world.WorldFluidBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Fills a jug with what lies in the world, like {@link gregtech.machine.tank.MeasuringPotItem} does. */
final class Scooping {
    /** Rivers never run dry, down to this far below their surface. */
    private static final int RIVER_DEPTH = 15;

    private Scooping() {}

    static boolean isPossible(BlockState state) {
        FluidState fluid = state.getFluidState();
        return state.getBlock() instanceof WorldFluidBlock || fluid.isSource() && (fluid.is(Fluids.WATER) || fluid.is(Fluids.LAVA));
    }

    /** Endless waters give as much as fits. Of anything else it is all or nothing. */
    static void scoop(IFluidHandler tank, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof WorldFluidBlock block) {
            scoop(tank, level, pos, block.contents(state), block.isEndless());
            return;
        }
        Fluid fluid = state.getFluidState().getType();
        boolean isEndless = fluid == Fluids.WATER && isRiver(level, pos);
        if (isEndless || state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
            scoop(tank, level, pos, new FluidStack(fluid, FluidType.BUCKET_VOLUME), isEndless);
        }
    }

    private static void scoop(IFluidHandler tank, Level level, BlockPos pos, FluidStack content, boolean isEndless) {
        if (content.isEmpty() || !isEndless && tank.fill(content, FluidAction.SIMULATE) != content.getAmount()) return;
        tank.fill(content, FluidAction.EXECUTE);
        if (!isEndless) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()); // Removing a fluid would leave it there.
    }

    @SuppressWarnings("deprecation") // Its replacement needs a server level or a chunk generator.
    private static boolean isRiver(Level level, BlockPos pos) {
        int surface = level.getSeaLevel() - 1;
        return level.getBiome(pos).is(BiomeTags.IS_RIVER) && pos.getY() <= surface && pos.getY() >= surface - RIVER_DEPTH;
    }
}
