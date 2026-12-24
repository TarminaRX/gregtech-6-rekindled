package gregtech.pipe;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * One side of a pipe, for machines and other mods.
 *
 * <p>All sides show the tanks, but only connected ones let anything through.
 *
 * @param side null for access without a direction, which is always possible
 */
record FluidPipeAccess(FluidPipeBlockEntity pipe, @Nullable Direction side) implements IFluidHandler {
    @Override
    public int getTanks() {
        return pipe.type().size().tanks();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return pipe.contentOf(tank);
    }

    @Override
    public int getTankCapacity(int tank) {
        return (int) Math.min(pipe.type().capacity(), Integer.MAX_VALUE);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack offered, FluidAction action) {
        return offered.isEmpty() || !letsThrough() ? 0 : pipe.fill(side, FluidKind.of(offered), offered.getAmount(), action.execute());
    }

    @Override
    public FluidStack drain(FluidStack wanted, FluidAction action) {
        return wanted.isEmpty() || !letsThrough() ? FluidStack.EMPTY : pipe.drain(FluidKind.of(wanted), wanted.getAmount(), action.execute());
    }

    /** As in the original, whoever takes something out has to say what. */
    @Override
    public FluidStack drain(int amount, FluidAction action) {
        return FluidStack.EMPTY;
    }

    private boolean letsThrough() {
        return side == null || pipe.letsThrough(side);
    }
}
