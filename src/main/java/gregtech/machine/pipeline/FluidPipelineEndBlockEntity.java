package gregtech.machine.pipeline;

import gregtech.registry.GTPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Fills the tanks at the other end with whatever is not too hot for the pipeline. */
public final class FluidPipelineEndBlockEntity extends PipelineEndBlockEntity<IFluidHandler> implements IFluidHandler {
    /** Shown while there is no other end, so that pipes can be connected before the pipeline is ready. */
    private static final int ONE_EMPTY_TANK = 1;

    public FluidPipelineEndBlockEntity(BlockPos pos, BlockState state) {
        super(GTPipelines.FLUID_END_ENTITY.get(), pos, state, Capabilities.FluidHandler.BLOCK);
    }

    @Override
    protected boolean fits(PipelineBlock pipe) {
        return !pipe.isForItems();
    }

    @Override
    public int getTanks() {
        return Math.max(ONE_EMPTY_TANK, atDestination(0, IFluidHandler::getTanks));
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return atDestination(FluidStack.EMPTY, tanks -> tank < tanks.getTanks() ? tanks.getFluidInTank(tank) : FluidStack.EMPTY);
    }

    @Override
    public int getTankCapacity(int tank) {
        return atDestination(0, tanks -> tank < tanks.getTanks() ? tanks.getTankCapacity(tank) : 0);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return atDestination(false, tanks -> tank < tanks.getTanks() && isCoolEnough(stack) && tanks.isFluidValid(tank, stack));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return resource.isEmpty() ? 0 : atDestination(0, tanks -> isCoolEnough(resource) ? tanks.fill(resource, action) : 0);
    }

    private boolean isCoolEnough(FluidStack fluid) {
        return pipe() != null && fluid.getFluidType().getTemperature(fluid) <= pipe().maxTemperature();
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return FluidStack.EMPTY;
    }
}
