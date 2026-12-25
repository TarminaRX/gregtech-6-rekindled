package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidAmount;
import gregtech.machine.multiblock.process.FluidFuel;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/**
 * What heat exchangers and diesel engines have in common: a fluid goes into the first tank, and what is left of it
 * comes out of the second. Free of Minecraft classes, so that unit tests can check the numbers.
 */
public abstract class FuelConverterProcess<F> {
    /** What it does to the world around it. */
    public interface Surroundings<F> {
        /** Offers energy to the neighbour. What it does not take is lost. */
        void emit(long amount);

        /** @return how much of the used fluid the block next to the outlet took */
        long pushOut(F fluid, long amount);

        /** Whether a fluid is a gas and nothing is in front of the outlet that could hold it back. */
        boolean blowsAway(F fluid);
    }

    /** Fluids that nothing can be made of are thrown away after this many ticks without work. */
    private static final int HISTORY_TICKS = Long.SIZE;
    private static final int TANK_TICKS = 10;
    private static final int BUFFERED_TICKS = 2;
    private static final int FULL_EFFICIENCY = 10_000;

    private final long rate;
    private final int efficiency;
    private final FluidFuel.Lookup<F> fuels;
    private final FuelTank<F> input;
    private final FuelTank<F> output;
    private long energy;
    private boolean active;
    private int ticksWithoutWork = HISTORY_TICKS;

    /**
     * @param rate       energy per tick
     * @param efficiency how much of the fuel's energy it uses, in 1/10000
     * @param output     for what is left of the fuel
     */
    FuelConverterProcess(long rate, int efficiency, FluidFuel.Lookup<F> fuels, FuelTank<F> output) {
        this.rate = rate;
        this.efficiency = efficiency;
        this.fuels = fuels;
        this.input = new FuelTank<>(tankSize(rate));
        this.output = output;
    }

    static long tankSize(long rate) {
        return rate * TANK_TICKS;
    }

    /** Gives off energy that is stored. */
    abstract void giveEnergy(Surroundings<F> surroundings);

    /** Whether it looks for more fuel at all. */
    abstract boolean takesFuel();

    abstract void release(Surroundings<F> surroundings);

    public final long rate() {
        return rate;
    }

    public final int efficiency() {
        return efficiency;
    }

    public final FuelTank<F> input() {
        return input;
    }

    public final FuelTank<F> output() {
        return output;
    }

    public final long energy() {
        return energy;
    }

    final void use(long amount) {
        energy -= amount;
    }

    /** The original does not save for how long it has been idle, so a rest that is too small is gone after loading. */
    public final void load(long energy) {
        this.energy = energy;
    }

    public final boolean accepts(F fluid) {
        return fuels.find(fluid) != null;
    }

    /** Whether it had fuel when it last needed some. */
    public final boolean isActive() {
        return active;
    }

    /** Whether it worked in one of the last 64 ticks, which is what it looks like. */
    public boolean looksActive() {
        return ticksWithoutWork < HISTORY_TICKS;
    }

    public final void tick(Surroundings<F> surroundings) {
        giveEnergy(surroundings);
        if (needsFuel() && takesFuel()) {
            active = false;
            if (hasRoom()) useFuel();
        }
        if (!output.isEmpty()) release(surroundings);
        ticksWithoutWork = active ? 0 : Math.min(HISTORY_TICKS, ticksWithoutWork + 1);
    }

    /** Whether it may start with another dose of fuel. */
    boolean hasRoom() {
        return true;
    }

    private boolean needsFuel() {
        return energy < rate * BUFFERED_TICKS;
    }

    private void useFuel() {
        if (input.isEmpty()) return;
        FluidFuel<F> fuel = fuels.find(input.fluid());
        if (fuel == null) {
            input.empty();
            return;
        }
        if (!hasRoomFor(fuel)) return;
        if (input.amount() < fuel.litres()) {
            if (ticksWithoutWork >= HISTORY_TICKS) input.empty();
            return;
        }
        active = true;
        while (needsFuel() && hasRoomFor(fuel) && input.amount() >= fuel.litres()) {
            input.drain(fuel.litres());
            energy += MaterialUnits.convert(fuel.energy(), FULL_EFFICIENCY, efficiency, Rounding.DOWN);
            if (!fuel.exhaust().isEmpty()) output.fill(fuel.exhaust().getFirst().fluid(), fuel.exhaust().getFirst().amount());
        }
    }

    /** Only the first kind of exhaust counts. */
    private boolean hasRoomFor(FluidFuel<F> fuel) {
        if (fuel.exhaust().isEmpty()) return true;
        FluidAmount<F> exhaust = fuel.exhaust().getFirst();
        return output.fits(exhaust);
    }
}
