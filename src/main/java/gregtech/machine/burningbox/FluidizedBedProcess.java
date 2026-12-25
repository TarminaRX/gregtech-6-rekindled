package gregtech.machine.burningbox;

/** The fire in a fluidized bed. Free of Minecraft classes, so that unit tests can check the numbers. */
final class FluidizedBedProcess {
    interface Surroundings extends FireSurroundings {
        /** @return whether the ashes of the last fuel are out of the way */
        boolean clearAshes();

        /** Uses up one piece of fuel with the calcite it needs. @return its energy, or 0 if there is not enough of both */
        long takeFuel();
    }

    private final HeatGenerator heat;
    private boolean burning;

    FluidizedBedProcess(long rate, int efficiency) {
        this.heat = new HeatGenerator(rate, efficiency);
    }

    void load(long energy, boolean burning) {
        heat.setEnergy(energy);
        this.burning = burning;
    }

    long energy() {
        return heat.energy();
    }

    boolean isBurning() {
        return burning;
    }

    void setBurning(boolean burning) {
        this.burning = burning;
    }

    /** It burns one piece per tick at most, so tiny ones are not enough for a strong box. */
    void tick(Surroundings surroundings) {
        if (!burning) {
            burning = surroundings.catchesFire();
            return;
        }
        if (heat.canBurn()) {
            surroundings.emitHeat();
            heat.burnOneTick();
            surroundings.spreadFire();
        }
        if (heat.needsFuel()) {
            surroundings.scorchFront();
            if (surroundings.clearAshes() && surroundings.hasAir()) heat.addFuel(surroundings.takeFuel());
        }
        if (!heat.canBurn()) burning = false;
    }
}
