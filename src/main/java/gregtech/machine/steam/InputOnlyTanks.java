package gregtech.machine.steam;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The tanks of a machine as pipes see them. They can look into all of them, but never take anything out. */
public abstract class InputOnlyTanks implements IFluidHandler {
    @Override
    public final FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public final FluidStack drain(int maxDrain, FluidAction action) {
        return FluidStack.EMPTY;
    }
}
