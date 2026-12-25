package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidAmount;

/** A tank that the arithmetic of generators looks into. {@code F} is whatever stands for a kind of fluid. */
public final class FuelTank<F> {
    private final long capacity;
    private F fluid;
    private long amount;

    public FuelTank(long capacity) {
        this.capacity = capacity;
    }

    public void set(F newFluid, long newAmount) {
        fluid = newAmount > 0 ? newFluid : null;
        amount = fluid == null ? 0 : newAmount;
    }

    /** What is in it, or null if it is empty. */
    public F fluid() {
        return fluid;
    }

    public long amount() {
        return amount;
    }

    public long capacity() {
        return capacity;
    }

    public boolean isEmpty() {
        return amount <= 0;
    }

    /** How much of an amount fits in. */
    public long room(F kind, long offered) {
        return isEmpty() || fluid.equals(kind) ? Math.clamp(capacity - amount, 0, offered) : 0;
    }

    /** @return how much went in */
    public long fill(F kind, long offered) {
        long filled = room(kind, offered);
        if (filled > 0) set(kind, amount + filled);
        return filled;
    }

    /** @return how much came out */
    public long drain(long wanted) {
        long drained = Math.clamp(wanted, 0, amount);
        set(fluid, amount - drained);
        return drained;
    }

    /** @return how much was in it */
    public long empty() {
        return drain(amount);
    }

    boolean fits(FluidAmount<F> added) {
        return room(added.fluid(), added.amount()) == added.amount();
    }
}
