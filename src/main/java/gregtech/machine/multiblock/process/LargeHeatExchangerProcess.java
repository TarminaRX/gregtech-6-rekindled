package gregtech.machine.multiblock.process;

/**
 * Takes the heat out of hot fluids, such as lava.
 *
 * <p><b>Hot fluids</b> go in through the eight outer parts of the bottom layer and through the main block in its middle.
 * <b>Cold fluids</b> are pushed out of the bottom of the main block, all at once. Pipes can also pull them out of the
 * main block. <b>Heat</b> leaves through the tops of the eight heat transmitters of the upper layer: each gives an
 * eighth in packets of 1, and what the block above does not take is lost.
 *
 * <p>Call {@link #tick} in every tick, even if the structure is not complete: the original does not check that.
 */
public final class LargeHeatExchangerProcess<F> {
    public interface Surroundings<F> {
        /** Offers this much heat to each of the eight blocks above the heat transmitters. */
        void emitHeat(long amountEach);

        /** @return how much of the cold fluid the block below the main block took */
        long pushOut(F fluid, long amount);
    }

    public static final int TRANSMITTERS = 8;
    /** Fluids that nothing can be made of are thrown away after this many ticks without work. */
    private static final int HISTORY_TICKS = Long.SIZE;
    private static final int HOT_TANK_TICKS = 10;
    private static final int COLD_TANK_TICKS = 20;
    private static final int BUFFERED_TICKS = 2;

    private final long output;
    private final FluidFuel.Lookup<F> fuels;
    private final ProcessTank<F> hotTank;
    /** It only stops when there is too much in it. A single dose of fuel can always go beyond that. */
    private final ProcessTank<F> coldTank = new ProcessTank<>(Long.MAX_VALUE);
    private long energy;
    private boolean active;
    private int ticksWithoutWork = HISTORY_TICKS;

    /** @param output heat per tick, "gt.output" */
    public LargeHeatExchangerProcess(long output, FluidFuel.Lookup<F> fuels) {
        this.output = output;
        this.fuels = fuels;
        hotTank = new ProcessTank<>(output * HOT_TANK_TICKS);
    }

    /** The original does not save for how long it has been idle, so a rest that is too small is gone after loading. */
    public void load(long energy) {
        this.energy = energy;
    }

    public long energy() {
        return energy;
    }

    public ProcessTank<F> hotTank() {
        return hotTank;
    }

    public ProcessTank<F> coldTank() {
        return coldTank;
    }

    /** Whether the hot tank is open for a fluid. */
    public boolean accepts(F fluid) {
        return fuels.find(fluid) != null;
    }

    /** Whether it had fuel when it last needed some. */
    public boolean isActive() {
        return active;
    }

    /** Whether its lights are on or blink: it worked in one of the last 64 ticks. */
    public boolean wasActive() {
        return ticksWithoutWork < HISTORY_TICKS;
    }

    public void tick(Surroundings<F> surroundings) {
        if (energy >= TRANSMITTERS) {
            long each = Math.min(output, energy) / TRANSMITTERS;
            energy -= each * TRANSMITTERS;
            surroundings.emitHeat(each);
        }
        if (needsFuel()) {
            active = false;
            if (coldTank.amount() < output * COLD_TANK_TICKS) useFuel();
        }
        if (energy < TRANSMITTERS) energy = 0;
        if (!coldTank.isEmpty()) coldTank.drain(surroundings.pushOut(coldTank.fluid(), coldTank.amount()));
        ticksWithoutWork = active ? 0 : Math.min(HISTORY_TICKS, ticksWithoutWork + 1);
    }

    private boolean needsFuel() {
        return energy < output * BUFFERED_TICKS;
    }

    private void useFuel() {
        if (hotTank.isEmpty()) return;
        FluidFuel<F> fuel = fuels.find(hotTank.fluid());
        if (fuel == null) {
            hotTank.empty();
            return;
        }
        if (!hasRoomFor(fuel)) return;
        if (hotTank.amount() < fuel.litres()) {
            if (!wasActive()) hotTank.empty();
            return;
        }
        active = true;
        while (needsFuel() && hasRoomFor(fuel) && hotTank.amount() >= fuel.litres()) {
            hotTank.drain(fuel.litres());
            energy += fuel.energy();
            if (!fuel.exhaust().isEmpty()) coldTank.fill(fuel.exhaust().getFirst().fluid(), fuel.exhaust().getFirst().amount());
        }
    }

    /** Only the first kind of exhaust counts. */
    private boolean hasRoomFor(FluidFuel<F> fuel) {
        return fuel.exhaust().isEmpty() || coldTank.fits(fuel.exhaust().getFirst());
    }
}
