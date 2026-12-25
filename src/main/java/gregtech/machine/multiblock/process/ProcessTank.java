package gregtech.machine.multiblock.process;

/** A tank inside a large machine that its arithmetic looks into. */
public final class ProcessTank<F> {
    private final long capacity;
    private F fluid;
    private long amount;

    ProcessTank(long capacity) {
        this.capacity = capacity;
    }

    /** For loading a saved tank. */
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

    public void empty() {
        set(null, 0);
    }

    boolean fits(FluidAmount<F> added) {
        return room(added.fluid(), added.amount()) == added.amount();
    }

    boolean isUnderHalf() {
        return amount < capacity - amount;
    }
}
