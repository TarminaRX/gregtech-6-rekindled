package gregtech.machine.tank;

import gregtech.registry.GTFluids;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A tank for a single fluid that can hold more than Minecraft can count in one stack. The largest drum needs that. */
public final class LargeTank implements IFluidHandler {
    private final long capacity;
    private final Runnable onChange;
    /** The kind of fluid. Its own amount does not matter. */
    private FluidStack fluid = FluidStack.EMPTY;
    private long amount;

    LargeTank(long capacity, Runnable onChange) {
        this.capacity = capacity;
        this.onChange = onChange;
    }

    long capacity() {
        return capacity;
    }

    long amount() {
        return amount;
    }

    boolean isEmpty() {
        return amount <= 0;
    }

    /** The contents, or as much of them as fits into a stack. */
    FluidStack contents() {
        return isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(clamp(amount));
    }

    void set(FluidStack newFluid, long newAmount) {
        fluid = newAmount <= 0 || newFluid.isEmpty() ? FluidStack.EMPTY : newFluid.copyWithAmount(1);
        amount = fluid.isEmpty() ? 0 : newAmount;
        onChange.run();
    }

    void empty() {
        set(FluidStack.EMPTY, 0);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, resource)) return 0;
        int filled = clamp(Math.min(resource.getAmount(), capacity - amount));
        if (filled > 0 && action.execute()) set(resource, amount + filled);
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.isSameFluidSameComponents(fluid, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        int drained = clamp(Math.min(maximum, amount));
        if (drained <= 0) return FluidStack.EMPTY;
        FluidStack result = fluid.copyWithAmount(drained);
        if (action.execute()) set(fluid, amount - drained);
        return result;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return contents();
    }

    @Override
    public int getTankCapacity(int tank) {
        return clamp(capacity);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    /** What the original tells about every tank. */
    public static Component describe(FluidStack fluid, long amount, long capacity) {
        if (fluid.isEmpty()) return Component.translatable("tooltip.gregtech.tank.capacity", format(capacity));
        String state = GTFluids.isGas(fluid) ? "tooltip.gregtech.tank.gaseous" : "tooltip.gregtech.tank.liquid";
        return Component.translatable("tooltip.gregtech.tank.contents",
                format(amount), fluid.getHoverName(), Component.translatable(state), format(capacity));
    }

    private static String format(long amount) {
        return String.format("%,d", amount);
    }

    private static int clamp(long value) {
        return Math.clamp(value, 0, Integer.MAX_VALUE);
    }
}
