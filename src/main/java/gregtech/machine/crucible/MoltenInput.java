package gregtech.machine.crucible;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Lets pipes fill a mold or basin. Nothing comes out again, because it becomes solid. */
record MoltenInput(CastingBlockEntity casting) implements IFluidHandler {
    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return casting.fillWith(resource, action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return FluidStack.EMPTY;
    }

    /** It differs for every metal, so this only says that there is a tank. */
    @Override
    public int getTankCapacity(int tank) {
        return FluidType.BUCKET_VOLUME;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return casting.fillWith(stack.copyWithAmount(Integer.MAX_VALUE), FluidAction.SIMULATE) > 0;
    }
}
