package gregtech.machine.extender;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** The tanks behind one side of an extender, whatever is there at the moment. */
record RelayedFluids(ExtenderBlockEntity extender, @Nullable Direction side) implements IFluidHandler {
    private @Nullable IFluidHandler tanks() {
        return extender.isRemoved() ? null : extender.fluidsBehind(side);
    }

    private @Nullable IFluidHandler tanks(int tank) {
        IFluidHandler tanks = tanks();
        return tanks != null && tank < tanks.getTanks() ? tanks : null;
    }

    /** At least one, so that pipes connect to an extender with nothing behind it yet. */
    @Override
    public int getTanks() {
        IFluidHandler tanks = tanks();
        return tanks == null ? 1 : Math.max(1, tanks.getTanks());
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        IFluidHandler tanks = tanks(tank);
        return tanks == null ? FluidStack.EMPTY : tanks.getFluidInTank(tank);
    }

    @Override
    public int getTankCapacity(int tank) {
        IFluidHandler tanks = tanks(tank);
        return tanks == null ? 0 : tanks.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack fluid) {
        IFluidHandler tanks = tanks(tank);
        return tanks != null && extender.lets(side, fluid) && tanks.isFluidValid(tank, fluid);
    }

    @Override
    public int fill(FluidStack fluid, FluidAction action) {
        IFluidHandler tanks = tanks();
        return tanks == null || fluid.isEmpty() || !extender.lets(side, fluid) ? 0 : tanks.fill(fluid, action);
    }

    @Override
    public FluidStack drain(FluidStack fluid, FluidAction action) {
        IFluidHandler tanks = tanks();
        return tanks == null || fluid.isEmpty() || !extender.lets(side, fluid) ? FluidStack.EMPTY : tanks.drain(fluid, action);
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        IFluidHandler tanks = tanks();
        FluidStack offered = tanks == null ? FluidStack.EMPTY : tanks.drain(maximum, FluidAction.SIMULATE);
        if (offered.isEmpty() || !extender.lets(side, offered)) return FluidStack.EMPTY;
        return action.simulate() ? offered : tanks.drain(offered, action);
    }
}
