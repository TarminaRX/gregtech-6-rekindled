package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidFuel;

/** Takes the heat out of hot fluids, such as lava. It gives off the last bit of heat as well, however little it is. */
public final class HeatExchangerProcess<F> extends FuelConverterProcess<F> {
    private static final int COLD_TANK_TICKS = 20;

    /** The cold tank has no limit of its own, but no new fuel is used while there is too much in it. */
    public HeatExchangerProcess(long rate, int efficiency, FluidFuel.Lookup<F> fuels) {
        super(rate, efficiency, fuels, new FuelTank<>(Long.MAX_VALUE));
    }

    @Override
    void giveEnergy(Surroundings<F> surroundings) {
        if (energy() <= 0) return;
        long given = Math.min(rate(), energy());
        surroundings.emit(given);
        use(given);
    }

    @Override
    boolean takesFuel() {
        return true;
    }

    @Override
    boolean hasRoom() {
        return output().amount() < rate() * COLD_TANK_TICKS;
    }

    @Override
    void release(Surroundings<F> surroundings) {
        output().drain(surroundings.pushOut(output().fluid(), output().amount()));
    }
}
