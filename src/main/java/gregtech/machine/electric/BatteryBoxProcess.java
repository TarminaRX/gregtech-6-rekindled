package gregtech.machine.electric;

import gregtech.machine.processing.PacketLimits;

import java.util.List;

/**
 * What a battery box does with the batteries in it. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>It has a store of its own, which it fills from its batteries when it runs low and empties into them when it runs
 * over. All of its current goes in and out there. Every battery adds one packet per tick to what it can give, and two to
 * what it can take.
 */
public final class BatteryBoxProcess {
    /** What a box can do with a battery. */
    interface Battery {
        /** Whether packets of the box can go in and out at all. */
        boolean fits();

        /** Whether it can be charged. */
        default boolean canCharge() {
            return fits();
        }

        long insert(long packets);

        long extract(long packets);
    }

    interface Surroundings {
        /** @return how many packets were used */
        long emit(long voltage, long packets);

        /** A packet was too big. With the original's default settings this only makes a noise. */
        void overcharge();
    }

    /** All in packets for each of its slots. */
    private static final int CAPACITY = 320;
    private static final int LOOKS_FULL = 300;
    private static final int PACKETS_PER_STEP = 40;
    private static final int LAST_STEP = CAPACITY / PACKETS_PER_STEP - 1;
    private static final int PACKETS_PER_SECOND = 40;
    private static final int INPUT_PACKETS_PER_BATTERY = 2;

    private final PacketLimits limits;
    private final long voltage;
    private final long capacity;
    private long energy;
    private int usable;
    private int chargeable;
    private long receivable;
    private int limit;

    public BatteryBoxProcess(long voltage, int slots) {
        this.voltage = voltage;
        limits = PacketLimits.around(voltage);
        capacity = voltage * CAPACITY * slots;
    }

    void load(long energy) {
        this.energy = energy;
    }

    /** @param limit the most packets that it gives in a tick, or 0 for as many as it has batteries */
    void limit(int limit) {
        this.limit = limit;
    }

    public PacketLimits input() {
        return limits;
    }

    public long energy() {
        return energy;
    }

    public long capacity() {
        return capacity;
    }

    Activity activity() {
        if (energy < voltage) return Activity.NONE;
        return energy >= capacity / CAPACITY * LOOKS_FULL ? Activity.ALWAYS : Activity.SOMETIMES;
    }

    /** Moves energy between its own store and the batteries. Has to be called once per second. */
    void balance(List<Battery> batteries) {
        long step = Math.min(LAST_STEP, energy * (LAST_STEP + 1) / capacity);
        if (step == 0) discharge(batteries, PACKETS_PER_SECOND);
        else if (step == 1) discharge(batteries, PACKETS_PER_SECOND / 2);
        else if (step == LAST_STEP - 1) charge(batteries, PACKETS_PER_SECOND / 2);
        else if (step == LAST_STEP) charge(batteries, PACKETS_PER_SECOND);
    }

    private void discharge(List<Battery> batteries, long packets) {
        for (Battery battery : batteries) energy += voltage * battery.extract(packets);
    }

    private void charge(List<Battery> batteries, long packets) {
        for (Battery battery : batteries) energy -= voltage * battery.insert(packets);
    }

    /** Has to be called whenever its batteries are others than before. */
    void count(List<Battery> batteries) {
        usable = (int) batteries.stream().filter(Battery::fits).count();
        chargeable = (int) batteries.stream().filter(Battery::canCharge).count();
    }

    void tick(Surroundings surroundings) {
        if (energy >= voltage && usable > 0) energy -= voltage * surroundings.emit(voltage, limit == 0 ? usable : Math.min(limit, usable));
        receivable = chargeable * voltage * INPUT_PACKETS_PER_BATTERY;
    }

    /** Works like {@link gregtech.energy.EnergyReceiver#insert}. */
    long insert(long size, long packets, boolean simulate, Surroundings surroundings) {
        long strength = Math.abs(size);
        if (strength == 0) return 0;
        // Too weak to go anywhere, but gone all the same.
        if (strength < limits.minimum()) return packets;
        if (receivable <= 0) return 0;
        if (strength > limits.maximum()) {
            if (!simulate) surroundings.overcharge();
            return packets;
        }
        if (energy >= capacity) return 0;
        long used = Math.min(packets, Math.ceilDiv(Math.min(capacity - energy, strength * packets), strength));
        // The original lets in the packet that goes beyond the limit as well.
        used = Math.min(used, receivable / strength + 1);
        if (!simulate) {
            receivable -= used * strength;
            energy += used * strength;
        }
        return used;
    }
}
