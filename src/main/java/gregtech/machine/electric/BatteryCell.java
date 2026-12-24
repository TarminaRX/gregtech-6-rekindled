package gregtech.machine.electric;

import gregtech.machine.processing.PacketLimits;

/**
 * How much a battery holds, and which packets go in and out. Free of Minecraft classes.
 *
 * @param capacity in EU or LU
 */
public record BatteryCell(long capacity, PacketLimits limits) {
    private static final long SMALL = 8;

    static BatteryCell of(long capacity, long size) {
        PacketLimits usual = PacketLimits.around(size);
        return new BatteryCell(capacity, new PacketLimits(usual.minimum() <= SMALL ? 1 : usual.minimum(), size, usual.maximum()));
    }

    boolean fits(long size) {
        return size >= limits.minimum() && size <= limits.maximum();
    }

    /** @return how many packets go in at once. The last one may be more than there is room for, and what is too much is lost */
    long accepted(long stored, long size, long packets) {
        if (packets < 1 || stored >= capacity || !fits(size)) return 0;
        return Math.max(1, Math.min(Math.min(limits.recommended(), packets), (capacity - stored) / size));
    }

    /** @return how many packets come out at once */
    long given(long stored, long size, long packets) {
        if (packets < 1 || stored < size || !fits(size)) return 0;
        return Math.min(Math.min(limits.recommended(), packets), stored / size);
    }
}
