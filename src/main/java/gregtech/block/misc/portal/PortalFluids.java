package gregtech.block.misc.portal;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** The tanks behind the other end of a portal, whatever is there at the moment. */
record PortalFluids(MiniPortalBlockEntity portal, Direction side) implements IFluidHandler {
    private @Nullable IFluidHandler tanks() {
        return portal.isRemoved() ? null : portal.fluidsBehind(side);
    }

    private @Nullable IFluidHandler tanks(int tank) {
        IFluidHandler tanks = tanks();
        return tanks != null && tank < tanks.getTanks() ? tanks : null;
    }

    /** At least one, so that pipes connect even if there is nothing at the other end yet. */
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
        return tanks != null && tanks.isFluidValid(tank, fluid);
    }

    @Override
    public int fill(FluidStack fluid, FluidAction action) {
        IFluidHandler tanks = tanks();
        return tanks == null ? 0 : tanks.fill(fluid, action);
    }

    @Override
    public FluidStack drain(FluidStack fluid, FluidAction action) {
        IFluidHandler tanks = tanks();
        return tanks == null ? FluidStack.EMPTY : tanks.drain(fluid, action);
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        IFluidHandler tanks = tanks();
        return tanks == null ? FluidStack.EMPTY : tanks.drain(maximum, action);
    }
}
