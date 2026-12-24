package gregtech.machine.rotation;

import gregtech.machine.processing.PacketLimits;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/**
 * Turns packets of energy into packets of another size or kind, once per tick. Free of Minecraft classes, so that unit
 * tests can check the numbers.
 *
 * <p>Nothing is kept for later. Whatever does not leave in the same tick is lost, up to what the machine takes at most.
 */
public final class ConverterProcess {
    /** What a converter does to the world around it. */
    interface Surroundings {
        /** @param size how big each packet is, always positive */
        void emit(long size, long packets);

        /** It was too much, again and again. With the original's default settings this only makes a noise. */
        void overcharge();
    }

    /** @param packets how many packets come out at once */
    record Conversion(PacketLimits input, PacketLimits output, long packets) {}

    /** Machines forgive this many overloads before they complain. */
    private static final int FORGIVEN_OVERLOADS = 100;
    private static final int TICKS_BETWEEN_RECOVERIES = 600;
    private static final int FIRST_RECOVERY = 5;
    /** Anything up to here works from a single unit of energy. */
    private static final long SMALL_INPUT = 16;
    private static final long SMALL_REVERSED_INPUT = 8;
    /** What is in a machine when its chunk loads does not count as an overload. */
    private static final int TICKS_AFTER_LOADING = 2;

    private final long capacity;
    private final Conversion forwards;
    private final Conversion backwards;
    private boolean reversed;
    private long energy;
    private int overloads;
    private boolean active;
    private boolean fast;
    private boolean negative;
    private long ticks;

    /**
     * @param input   recommended size of the packets going in
     * @param output  recommended size of the packets coming out
     * @param packets how many of those come out at once
     */
    public ConverterProcess(long input, long output, long packets) {
        PacketLimits in = new PacketLimits(input <= SMALL_INPUT ? 1 : input / 2, input, input * 2);
        PacketLimits out = PacketLimits.around(output);
        capacity = in.maximum();
        forwards = new Conversion(in, out, packets);
        // The other way round, all the small packets become a single big one.
        backwards = new Conversion(
                new PacketLimits(out.minimum() <= SMALL_REVERSED_INPUT ? 1 : out.minimum(), input, Math.max(input, out.maximum() * packets)),
                new PacketLimits(input * 3 / 4, input, in.maximum()), 1);
    }

    void load(long energy, boolean reversed) {
        this.energy = energy;
        this.reversed = reversed;
    }

    Conversion conversion() {
        return reversed ? backwards : forwards;
    }

    public PacketLimits input() {
        return conversion().input;
    }

    public PacketLimits output() {
        return conversion().output;
    }

    public long packets() {
        return conversion().packets;
    }

    public long energy() {
        return energy;
    }

    /** Whether output becomes input. */
    public boolean isReversed() {
        return reversed;
    }

    /** Swaps input and output. What is inside is lost, so that it cannot be too much for the other direction. */
    void reverse() {
        reversed = !reversed;
        clear();
    }

    void clear() {
        energy = 0;
    }

    /** Whether there was enough energy in the last tick to do anything. */
    public boolean isActive() {
        return active;
    }

    /** Whether it gave more than the recommended size in the last tick. */
    public boolean isFast() {
        return fast;
    }

    /** Whether the last packets had a negative size, which means that they turned counterclockwise. */
    public boolean isNegative() {
        return negative;
    }

    /** Energy that does not come in packets. */
    void add(long amount) {
        energy += amount;
    }

    /** Works like {@link gregtech.energy.EnergyReceiver#insert}. */
    long insert(long size, long packets, boolean simulate, Surroundings surroundings) {
        long strength = Math.abs(size);
        if (strength == 0) return 0;
        // Too weak to move anything, but gone all the same.
        if (strength < input().minimum()) return packets;
        if (!simulate) negative = size < 0;
        if (strength > input().maximum()) {
            if (!simulate) overload(surroundings);
            return packets;
        }
        if (energy >= capacity) return 0;
        long wanted = Math.min(capacity - energy, strength * packets);
        long used = Math.min(packets, Math.ceilDiv(wanted, strength));
        if (!simulate) energy += used * strength;
        return used;
    }

    void tick(Surroundings surroundings) {
        ticks++;
        convert(surroundings);
        if (ticks % TICKS_BETWEEN_RECOVERIES == FIRST_RECOVERY && !active && overloads > 0) overloads--;
    }

    private void convert(Surroundings surroundings) {
        long size = MaterialUnits.convert(energy, input().recommended(), output().recommended(), Rounding.DOWN);
        active = size >= output().minimum();
        fast = size > output().recommended();
        if (size > output().maximum()) {
            if (ticks > TICKS_AFTER_LOADING) overload(surroundings);
            energy = 0;
            return;
        }
        if (active) surroundings.emit(size, packets());
        energy = Math.max(0, energy - input().maximum());
    }

    private void overload(Surroundings surroundings) {
        if (overloads < FORGIVEN_OVERLOADS) {
            overloads++;
            energy = 0;
        } else {
            surroundings.overcharge();
        }
    }
}
