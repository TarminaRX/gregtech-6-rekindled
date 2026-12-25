package gregtech.machine.processing;

import gregtech.energy.EnergyType;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/** The energy buffer and the current job of one machine. */
public final class MachineProcess {
    private static final int FULL_EFFICIENCY = 10_000;
    /** Machines whose parallel runs take longer plan at most this many ticks ahead. */
    private static final long LONGEST_BATCH = 600;

    /** Everything that has to be saved with the world. */
    public record State(long storedEnergy, long energyPerTick, long progress, long requiredEnergy,
                        boolean pushed, boolean pushedBefore) {
        public static final State IDLE = new State(0, 0, 0, 0, false, false);
    }

    private final ProcessSettings settings;
    private long storedEnergy;
    private long energyPerTick;
    private long progress;
    private long requiredEnergy;
    private boolean pushed;
    private boolean pushedBefore;

    public MachineProcess(ProcessSettings settings) {
        this.settings = settings;
    }

    public State state() {
        return new State(storedEnergy, energyPerTick, progress, requiredEnergy, pushed, pushedBefore);
    }

    public void restore(State state) {
        storedEnergy = state.storedEnergy;
        energyPerTick = state.energyPerTick;
        progress = state.progress;
        requiredEnergy = state.requiredEnergy;
        pushed = state.pushed;
        pushedBefore = state.pushedBefore;
    }

    public boolean isPacketTooBig(long packetSize) {
        return Math.abs(packetSize) > settings.limits().maximum();
    }

    /**
     * Fills the buffer with packets that are not too big.
     *
     * @return how many packets were used up. Packets that are too small are used up without any effect.
     */
    public long insert(long packetSize, long packets, boolean simulate) {
        long size = Math.abs(packetSize);
        if (size == 0) return 0;
        if (size < settings.limits().minimum() && !settings.energyType().addsUpFromSmallPackets()) return packets;

        // The last packet may overfill the buffer, because packets cannot be split.
        long room = Math.min(settings.limits().maximum() - storedEnergy, size * packets);
        long used = Math.max(0, Math.min(packets, room / size + (room % size != 0 ? 1 : 0)));
        if (!simulate) {
            pushed = packetSize > 0;
            storedEnergy += used * size;
        }
        return used;
    }

    /** Time passes for free. Call at the start of every tick. */
    public void passTime() {
        if (settings.energyType() == EnergyType.TIME) storedEnergy++;
    }

    /** Whether there is enough energy to do anything this tick. */
    public boolean hasEnoughEnergy() {
        return storedEnergy >= settings.limits().minimum() && storedEnergy >= energyPerTick;
    }

    /** Machines do not store energy: whatever they could have used this tick is gone. */
    public void drainBuffer() {
        storedEnergy = Math.max(0, storedEnergy - settings.limits().maximum());
    }

    /** How often a recipe can run at once, before looking at items. */
    public int runsWithinBatchLimit(long recipeEnergyPerTick, long recipeDuration) {
        int runs = settings.parallelRuns();
        if (!settings.parallelRunsTakeLonger()) return runs;
        long perRun = Math.max(1, recipeEnergyPerTick * recipeDuration);
        return Math.clamp(settings.limits().maximum() * LONGEST_BATCH / perRun, 1, runs);
    }

    /** Limits parallel runs to what the recommended power can supply. A single run is always allowed. */
    public int runsWithinPower(int runs, long recipeEnergyPerTick) {
        if (runs <= 1 || settings.parallelRunsTakeLonger() || settings.energyType() == EnergyType.TIME) return runs;
        return Math.clamp(settings.limits().recommended() / Math.max(1, recipeEnergyPerTick), 1, runs);
    }

    /** Starts a job. Progress left over from the previous one counts towards it. */
    public void start(long recipeEnergyPerTick, long recipeDuration, int runs) {
        long duration = Math.max(1, recipeDuration);
        if (settings.parallelRunsTakeLonger()) {
            energyPerTick = Math.max(1, recipeEnergyPerTick);
            duration *= runs;
        } else {
            energyPerTick = Math.max(1, settings.energyType() == EnergyType.TIME ? recipeEnergyPerTick : recipeEnergyPerTick * runs);
        }
        requiredEnergy = Math.max(1, MaterialUnits.convert(
                energyPerTick * duration, settings.efficiency(), FULL_EFFICIENCY, Rounding.UP));
        if (!settings.cheapOverclocking()) overclock();
    }

    /** Four times the power for half the time, until the recipe needs what the machine takes in anyway. */
    private void overclock() {
        PacketLimits limits = settings.limits();
        while (energyPerTick < limits.minimum() && energyPerTick * 4 <= limits.maximum()) {
            energyPerTick *= 4;
            requiredEnergy *= 2;
        }
    }

    public boolean hasJob() {
        return requiredEnergy > 0;
    }

    /** Puts this tick's energy into the job. */
    public void advance() {
        if (progress <= requiredEnergy) progress += Math.min(settings.limits().maximum(), storedEnergy);
    }

    /** Whether the results are due. Pistons deliver only at the end of a stroke. */
    public boolean isJobDone() {
        return progress >= requiredEnergy && (!settings.energyType().alternates() || pushedBefore && !pushed);
    }

    /** Remembers the direction of the stroke. Call at the end of every tick with energy. */
    public void endStroke() {
        pushedBefore = pushed;
    }

    /** Ends a job whose results were all delivered. Surplus energy carries over to the next one. */
    public void finish() {
        progress -= requiredEnergy;
        energyPerTick = 0;
        requiredEnergy = 0;
    }

    /** Holds a finished job until there is room for its results. It needs no power meanwhile, and surplus is lost. */
    public void waitForRoom() {
        energyPerTick = 0;
        progress = requiredEnergy;
    }

    /** Forgets the current job. The energy in the buffer stays. */
    public void abandon() {
        progress = 0;
        energyPerTick = 0;
        requiredEnergy = 0;
    }

    /** Called when there was energy but nothing to do. */
    public void resetProgress() {
        progress = 0;
    }

    /** Called when energy ran out. The job itself stays, but has to start over in most machines. */
    public void interrupt() {
        if (!settings.keepsProgressWhenIdle()) progress = 0;
    }

    /** How far the job is, from 0 to {@code scale}, rounded up. */
    public int scaledProgress(int scale) {
        return (int) MaterialUnits.convert(Math.min(progress, requiredEnergy), requiredEnergy, scale, Rounding.UP);
    }
}
