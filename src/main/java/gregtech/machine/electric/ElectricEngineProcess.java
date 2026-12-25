package gregtech.machine.electric;

import gregtech.machine.flux.FluxExchange;
import gregtech.machine.processing.PacketLimits;

/**
 * Turns electricity or flux into piston strokes. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>Unlike other electric machines it wastes nothing, and it can be set to anything between a sixteenth and twice of its
 * usual strength. The stronger it is, the faster it strikes.
 */
public final class ElectricEngineProcess {
    /** Where the strokes go. */
    interface Surroundings {
        /** @param strength positive for a push and negative for a pull */
        void strike(long strength);

        /** A packet was too big. With the original's default settings this only makes a noise. */
        void overcharge();
    }

    public static final int SETTINGS = 32;
    /** Its usual strength. */
    public static final int NORMAL_SETTING = 15;
    private static final int STROKE_PHASES = 4;

    private final PacketLimits input;
    private final long output;
    private int setting = NORMAL_SETTING;
    private int stroke;
    private long energy;
    private boolean active;
    private long ticks;

    public ElectricEngineProcess(long input, long output) {
        this.input = PacketLimits.around(input);
        this.output = output;
    }

    void load(long energy, int stroke, boolean active) {
        this.energy = energy;
        this.stroke = stroke;
        this.active = active;
    }

    void set(int setting) {
        this.setting = setting;
    }

    public PacketLimits input() {
        return input;
    }

    public long output() {
        return output;
    }

    public long energy() {
        return energy;
    }

    int stroke() {
        return stroke;
    }

    public boolean isActive() {
        return active;
    }

    /** What it uses per tick at the moment. */
    public long energyPerTick() {
        return Math.ceilDiv(input.recommended() * (setting + 1), NORMAL_SETTING + 1);
    }

    /** What it gives per tick at the moment. */
    public long strength() {
        return output * (setting + 1) / (NORMAL_SETTING + 1);
    }

    /** Works like {@link gregtech.energy.EnergyReceiver#insert}. */
    long insert(long size, long packets, boolean simulate, Surroundings surroundings) {
        long voltage = Math.abs(size);
        if (voltage == 0) return 0;
        if (voltage < input.minimum()) return packets;
        if (voltage > input.maximum()) {
            if (!simulate) surroundings.overcharge();
            return packets;
        }
        long room = Math.max(0, input.maximum() - energy);
        long used = Math.min(packets, Math.ceilDiv(Math.min(room, voltage * packets), voltage));
        if (!simulate) energy += used * voltage;
        return used;
    }

    /** The same for flux, which has no packets that could be too weak. */
    long insertFlux(long size, long packets, boolean simulate) {
        long used = FluxExchange.accepted(energy, input.maximum(), size, packets);
        if (!simulate) energy += used * size;
        return used;
    }

    void tick(Surroundings surroundings) {
        ticks++;
        if (active && ticks % (SETTINGS - setting) == 0) stroke = (stroke + 1) % STROKE_PHASES;
        active = energy >= energyPerTick();
        if (!active) return;
        surroundings.strike(stroke < STROKE_PHASES / 2 ? strength() : -strength());
        energy -= energyPerTick();
    }
}
