package gregtech.machine.basic;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** What pipes, funnels and taps can do on one side of a machine. */
final class MachineFluidAccess implements IFluidHandler {
    private final MachineTanks tanks;
    private final boolean isInput;
    private final boolean isOutput;
    private final Predicate<FluidStack> isUseful;
    private final List<FluidTank> visible;
    /** Decides which output is emptied first if nobody asks for a certain fluid. */
    private final int turn;

    /** @param isUseful see {@link MachineTanks#fill} */
    MachineFluidAccess(MachineTanks tanks, boolean isInput, boolean isOutput, Predicate<FluidStack> isUseful, long seconds) {
        this.tanks = tanks;
        this.isInput = isInput;
        this.isOutput = isOutput;
        this.isUseful = isUseful;
        this.visible = Stream.concat(isInput ? tanks.inputs().stream() : Stream.empty(),
                isOutput ? tanks.outputs().stream() : Stream.empty()).toList();
        this.turn = tanks.outputs().isEmpty() ? 0 : (int) (seconds % tanks.outputs().size());
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return isInput ? tanks.fill(resource, isUseful, action) : 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!isOutput) return FluidStack.EMPTY;
        for (FluidTank tank : tanks.outputs()) {
            FluidStack drained = tank.drain(resource, action);
            if (!drained.isEmpty()) return drained;
        }
        return FluidStack.EMPTY;
    }

    /** The outputs take turns, a second each, so that none of them blocks the others. */
    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        if (!isOutput) return FluidStack.EMPTY;
        int count = tanks.outputs().size();
        for (int i = 0; i < count; i++) {
            FluidStack drained = tanks.outputs().get((turn + i) % count).drain(maximum, action);
            if (!drained.isEmpty()) return drained;
        }
        return FluidStack.EMPTY;
    }

    @Override
    public int getTanks() {
        return visible.size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return visible.get(tank).getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return visible.get(tank).getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return isInput && tank < tanks.inputs().size() && isUseful.test(stack);
    }
}
