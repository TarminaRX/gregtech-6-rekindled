package gregtech.machine.burningbox;

import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/** The heat stored in a burning box. Free of Minecraft classes, so that unit tests can check the numbers. */
final class HeatGenerator {
    private static final int FULL_EFFICIENCY = 10_000;

    private final long rate;
    private final int efficiency;
    private long energy;

    /**
     * @param rate       heat per tick
     * @param efficiency how much of the fuel's energy becomes heat, in 1/10000
     */
    HeatGenerator(long rate, int efficiency) {
        this.rate = rate;
        this.efficiency = efficiency;
    }

    long energy() {
        return energy;
    }

    void setEnergy(long energy) {
        this.energy = energy;
    }

    /** Whether it can give off its full rate. If not, the fire dies. */
    boolean canBurn() {
        return energy >= rate;
    }

    boolean needsFuel() {
        return energy < rate * 2;
    }

    /** Uses up one tick of heat, no matter whether anything takes it. */
    void burnOneTick() {
        energy -= rate;
    }

    void addFuel(long fuelEnergy) {
        energy += MaterialUnits.convert(fuelEnergy, FULL_EFFICIENCY, efficiency, Rounding.DOWN);
    }
}
