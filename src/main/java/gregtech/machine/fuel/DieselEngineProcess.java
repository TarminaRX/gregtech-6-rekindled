package gregtech.machine.fuel;

import gregtech.machine.multiblock.process.FluidFuel;

/** Burns fuel and turns a shaft with it. When it is switched off, it still uses up what it has burnt already. */
public final class DieselEngineProcess<F> extends FuelConverterProcess<F> {
    private boolean stopped;

    public DieselEngineProcess(long rate, int efficiency, FluidFuel.Lookup<F> fuels) {
        super(rate, efficiency, fuels, new FuelTank<>(tankSize(rate)));
    }

    public boolean isStopped() {
        return stopped;
    }

    public void setStopped(boolean stopped) {
        this.stopped = stopped;
    }

    @Override
    public boolean looksActive() {
        return !stopped && super.looksActive();
    }

    @Override
    void giveEnergy(Surroundings<F> surroundings) {
        if (energy() < rate()) return;
        surroundings.emit(rate());
        use(rate());
    }

    @Override
    boolean takesFuel() {
        return !stopped;
    }

    @Override
    void release(Surroundings<F> surroundings) {
        output().drain(surroundings.pushOut(output().fluid(), output().amount()));
        if (!output().isEmpty() && surroundings.blowsAway(output().fluid())) output().empty();
    }
}
