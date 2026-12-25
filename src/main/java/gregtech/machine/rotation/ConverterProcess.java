package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.machine.processing.PacketLimits;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;

/**
 * Turns packets of energy into packets of another size or kind, once per tick. Free of Minecraft classes, so that unit
 * tests can check the numbers.
 *
 * <p>Most of them keep nothing for later. Whatever does not leave in the same tick is lost, up to what the machine takes at
 * most. Electric transformers are different: what they cannot get rid of stays, and until then they take no more.
 */
public final class ConverterProcess {
    /** What a converter does to the world around it. */
    public interface Surroundings {
        /**
         * @param size how big each packet is, always positive
         * @return how many packets were used
         */
        long emit(long size, long packets);

        /** It was too much, again and again. With the original's default settings this only makes a noise. */
        void overcharge();
    }

    /**
     * What depends on the kinds of energy.
     *
     * @param wastesEnergy     whether energy that was not used is lost
     * @param limitsOutput     whether it never gives more than its maximum, instead of being overloaded
     * @param sendsSingleUnits whether the energy that comes out has no packets worth speaking of, like heat
     */
    public record Rules(boolean wastesEnergy, boolean limitsOutput, boolean sendsSingleUnits) {
        static final Rules ROTATION = new Rules(true, false, false);

        public static Rules of(EnergyType input, EnergyType output, boolean wastesEnergy) {
            return new Rules(wastesEnergy, input == EnergyType.ELECTRICITY, output.addsUpFromSmallPackets());
        }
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

    /** A selector cover can lower the output in this many steps. */
    private static final int STEPS = 16;

    private final Rules rules;
    private final long capacity;
    private final Conversion forwards;
    private final Conversion backwards;
    private boolean reversed;
    private long energy;
    private int overloads;
    private boolean active;
    private boolean fast;
    private boolean negative;
    /** Whether something took any of its energy in the last tick. */
    private boolean emitting;
    private long ticks;
    private int setting;

    /** One that turns rotation into something else. */
    public ConverterProcess(long input, long output, long packets) {
        this(input, output, packets, Rules.ROTATION);
    }

    /**
     * @param input   recommended size of the packets going in
     * @param output  recommended size of the packets coming out
     * @param packets how many of those come out at once
     */
    public ConverterProcess(long input, long output, long packets, Rules rules) {
        this.rules = rules;
        PacketLimits in = new PacketLimits(input <= SMALL_INPUT ? 1 : input / 2, input, input * 2);
        PacketLimits out = PacketLimits.around(output);
        capacity = in.maximum();
        forwards = new Conversion(in, out, packets);
        // The other way round, all the small packets become a single big one.
        backwards = new Conversion(
                new PacketLimits(out.minimum() <= SMALL_REVERSED_INPUT ? 1 : out.minimum(), input, Math.max(input, out.maximum() * packets)),
                new PacketLimits(input * 3 / 4, input, in.maximum()), 1);
    }

    public void load(long energy, boolean reversed) {
        this.energy = energy;
        this.reversed = reversed;
    }

    public boolean wastesEnergy() {
        return rules.wastesEnergy;
    }

    /** Only matters for those that waste nothing. */
    public void loadStuck(boolean stuck) {
        active = stuck;
        emitting = false;
    }

    /** @param setting from 0 to 15: how many sixteenths of its maximum it should not give */
    public void limit(int setting) {
        this.setting = setting;
    }

    private long limited(long maximum, Rounding rounding) {
        return MaterialUnits.convert(maximum, STEPS, STEPS - setting, rounding);
    }

    /** Whether it has energy that nobody takes. It is closed until somebody does. */
    public boolean isStuck() {
        return !rules.wastesEnergy && active && !emitting;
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
    public void reverse() {
        reversed = !reversed;
        clear();
        active = false;
    }

    public void clear() {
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
    public long insert(long size, long packets, boolean simulate, Surroundings surroundings) {
        long strength = Math.abs(size);
        if (strength == 0 || isStuck()) return 0;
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

    public void tick(Surroundings surroundings) {
        ticks++;
        convert(surroundings);
        if (ticks % TICKS_BETWEEN_RECOVERIES == FIRST_RECOVERY && !active && overloads > 0) overloads--;
    }

    private void convert(Surroundings surroundings) {
        long size = MaterialUnits.convert(energy, input().recommended(), output().recommended(), Rounding.DOWN);
        if (setting > 0) size = Math.min(size, limited(output().maximum(), Rounding.DOWN));
        active = size >= output().minimum();
        fast = size > output().recommended();
        emitting = false;
        if (size > output().maximum()) {
            if (!rules.limitsOutput) {
                if (ticks > TICKS_AFTER_LOADING) overload(surroundings);
                energy = 0;
                return;
            }
            size = output().maximum();
        }
        if (active) emit(size, surroundings);
        if (rules.wastesEnergy) energy = Math.max(0, energy - limited(input().maximum(), Rounding.UP));
    }

    private void emit(long size, Surroundings surroundings) {
        long units = rules.sendsSingleUnits ? surroundings.emit(1, size * packets()) : surroundings.emit(size, packets()) * size;
        emitting = units > 0;
        if (rules.wastesEnergy) return;
        energy -= MaterialUnits.convert(units, output().recommended() * packets(), input().recommended(), Rounding.UP);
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
