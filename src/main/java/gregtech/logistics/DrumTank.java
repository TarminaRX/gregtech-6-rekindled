package gregtech.logistics;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.function.Predicate;

/** The tank of a logistics drum, in the world or on an item. Whoever has it says where the contents are kept. */
abstract class DrumTank implements IFluidHandler {
    private final int capacity;
    private final Predicate<FluidStack> filter;

    DrumTank(int capacity, Predicate<FluidStack> filter) {
        this.capacity = capacity;
        this.filter = filter;
    }

    abstract DrumContents contents();

    abstract void setContents(DrumContents contents);

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        DrumContents contents = contents();
        if (!contents.allows(resource) || !filter.test(resource)) return 0;
        int filled = Math.min(resource.getAmount(), capacity - contents.amount());
        if (filled > 0 && action.execute()) setContents(contents.withFluid(resource, contents.amount() + filled));
        return Math.max(0, filled);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.isSameFluidSameComponents(contents().fluid(), resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        DrumContents contents = contents();
        int drained = Math.min(maximum, contents.amount());
        if (drained <= 0) return FluidStack.EMPTY;
        if (action.execute()) setContents(contents.withAmount(contents.amount() - drained));
        return contents.kind().copy().copyWithAmount(drained);
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return contents().fluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return capacity;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return contents().allows(stack) && filter.test(stack);
    }
}
