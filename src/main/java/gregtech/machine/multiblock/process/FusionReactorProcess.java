package gregtech.machine.multiblock.process;

import gregtech.energy.EnergyType;
import gregtech.machine.processing.PacketLimits;

/**
 * What a fusion reactor needs beyond {@link gregtech.machine.processing.MachineProcess}: light to start, and the
 * electricity that comes out. Its recipes run on {@link EnergyType#TIME} and only need the ingredients once they run.
 *
 * <p>A recipe takes its ingredients right away, but stands still until lasers have delivered its start energy, all in
 * all and not per tick. That is due again whenever the reactor was not running, or the recipe changes. As long as one
 * run of the same recipe follows the other, no more light is needed. A reactor that is switched
 * off or damaged goes on later where it was, without new light for that job.
 *
 * <p>In a tick of the machine, with its {@code MachineProcess} next to this:
 * <ol>
 *   <li>if there is no job, look for a recipe, {@code MachineProcess.start(eut, duration, 1)} and {@link #start}
 *   <li>if there is a job and {@link #isCharged}, offer {@link #electricity} as one packet if it is not 0, then
 *       {@code advance()}. Otherwise the job waits
 *   <li>when the results are out, or have to wait for room, {@link #endJob}
 *   <li>{@link #setActive} with whether the job went on in this tick. False if there is no job, no complete structure or
 *       if it was switched off
 * </ol>
 *
 * <p><b>Light</b> goes in through the ring of outer walls in the middle layer, but for the four electric interfaces of
 * that ring (north, south, west and east). <b>Electricity</b> leaves through those four: the first in the order north,
 * south, west, east that takes the packet gets it, and nobody else does. If none does, it is lost. The neighbours are 10
 * blocks from the centre, which is 2 behind the main block. <b>Fluids and items</b> go in and out through the outer walls
 * above and below the ring, and nothing is pushed out. The ring looks different while it is active, design 6 instead of 5.
 */
public final class FusionReactorProcess {
    private final PacketLimits laserLimits;
    private long missingLight;
    private long electricity;
    private Object recipe;
    private boolean active;

    /** @param laserLimits "gt.input.min", "gt.input" and "gt.input.max", which count for the light as well */
    public FusionReactorProcess(PacketLimits laserLimits) {
        this.laserLimits = laserLimits;
    }

    public void load(long missingLight, long electricity, boolean active) {
        this.missingLight = missingLight;
        this.electricity = electricity;
        this.active = active;
    }

    /** Light that is still needed to start. Can be below 0, if the last packet was more than enough. */
    public long missingLight() {
        return missingLight;
    }

    /** Whether the job can go on. */
    public boolean isCharged() {
        return missingLight <= 0;
    }

    /** What the current job gives per tick. */
    public long electricity() {
        return electricity;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    /**
     * A recipe begins.
     *
     * @param newRecipe   anything that is equal for the same recipe
     * @param eut         its power in the original, which is below 0 because it gives energy
     * @param startEnergy its special value
     */
    public void start(Object newRecipe, long eut, long startEnergy) {
        if (!active || recipe != null && !recipe.equals(newRecipe)) missingLight = startEnergy;
        recipe = newRecipe;
        electricity = Math.max(0, -eut);
    }

    public void endJob() {
        electricity = 0;
        missingLight = 0;
    }

    /**
     * Light from a laser. Check with {@link #isTooStrong} first, and take nothing while the reactor is switched off.
     *
     * @return how many packets were used, which is all of them until there is enough
     */
    public long insertLight(long size, long packets, boolean simulate) {
        if (isTooStrong(size)) return packets;
        if (isCharged()) return 0;
        if (!simulate) missingLight -= Math.abs(size) * packets;
        return packets;
    }

    /** Such a packet overcharges the machine, whether it needs light or not. */
    public boolean isTooStrong(long size) {
        return Math.abs(size) > laserLimits.maximum();
    }
}
