package gregtech.machine.burningbox;

import gregtech.machine.fuel.FuelTank;
import gregtech.machine.multiblock.process.FluidFuel;

/**
 * The fire in a burning box for liquids or gas. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>If the fuel runs out, it lights itself again for a few seconds, and nothing is left of the fuel but heat.
 */
final class FluidBurnerProcess<F> {
    /** How long it lights itself again after it was lit or had fuel. */
    static final int GLOWING_TICKS = 100;
    private static final int TANK_TICKS = 10;

    private final HeatGenerator heat;
    private final FluidFuel.Lookup<F> fuels;
    private final FuelTank<F> tank;
    private boolean burning;
    private int glowing;

    FluidBurnerProcess(long rate, int efficiency, FluidFuel.Lookup<F> fuels) {
        this.heat = new HeatGenerator(rate, efficiency);
        this.fuels = fuels;
        this.tank = new FuelTank<>(rate * TANK_TICKS);
    }

    void load(long energy, boolean burning, int glowing) {
        heat.setEnergy(energy);
        this.burning = burning;
        this.glowing = glowing;
    }

    FuelTank<F> tank() {
        return tank;
    }

    long energy() {
        return heat.energy();
    }

    boolean isBurning() {
        return burning;
    }

    int glowing() {
        return glowing;
    }

    /** Whether it burns or would start to with some fuel. It is too hot to touch then, and gives no fuel back. */
    boolean isHot() {
        return burning || glowing > 0;
    }

    boolean accepts(F fluid) {
        return fuels.find(fluid) != null;
    }

    void light() {
        burning = true;
        glowing = GLOWING_TICKS;
    }

    void extinguish() {
        burning = false;
        glowing = 0;
    }

    void tick(FireSurroundings surroundings) {
        if (isHot()) burn(surroundings);
        else if (surroundings.catchesFire()) burning = true;
        if (glowing > 0) glowing--;
    }

    private void burn(FireSurroundings surroundings) {
        if (heat.canBurn()) {
            surroundings.emitHeat();
            heat.burnOneTick();
            surroundings.spreadFire();
        }
        if (heat.needsFuel()) {
            burning = false;
            surroundings.scorchFront();
            if (surroundings.hasAir()) useFuel();
            else glowing = 0;
        }
        if (!heat.canBurn()) burning = false;
    }

    /** A rest that is too small for anything disappears, so that another fuel can follow. */
    private void useFuel() {
        FluidFuel<F> fuel = tank.isEmpty() ? null : fuels.find(tank.fluid());
        if (fuel == null || tank.amount() < fuel.litres()) {
            tank.empty();
            return;
        }
        burning = true;
        glowing = GLOWING_TICKS;
        do {
            tank.drain(fuel.litres());
            heat.addFuel(fuel.energy());
        } while (heat.needsFuel() && tank.amount() >= fuel.litres());
    }
}
