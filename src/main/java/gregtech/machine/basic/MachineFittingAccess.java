package gregtech.machine.basic;

import gregtech.registry.GTFluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Funnels fill the inputs. Taps empty the outputs first and then the inputs, but gases come last. */
record MachineFittingAccess(MachineTanks tanks, Predicate<FluidStack> isUseful) implements IFluidHandler {
    private List<FluidTank> all() {
        return Stream.concat(tanks.outputs().stream(), tanks.inputs().stream()).toList();
    }

    /** Sorting keeps the order of those that are equal. */
    private Stream<FluidTank> inOrder() {
        return all().stream().filter(tank -> !tank.isEmpty()).sorted(Comparator.comparing(tank -> GTFluids.isGas(tank.getFluid())));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return tanks.fill(resource, isUseful, action);
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        return inOrder().findFirst().map(tank -> tank.drain(maximum, action)).orElse(FluidStack.EMPTY);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return inOrder().filter(tank -> FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)).findFirst()
                .map(tank -> tank.drain(resource, action)).orElse(FluidStack.EMPTY);
    }

    @Override
    public int getTanks() {
        return all().size();
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return all().get(tank).getFluid();
    }

    @Override
    public int getTankCapacity(int tank) {
        return all().get(tank).getCapacity();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return tank >= tanks.outputs().size() && isUseful.test(stack);
    }
}
