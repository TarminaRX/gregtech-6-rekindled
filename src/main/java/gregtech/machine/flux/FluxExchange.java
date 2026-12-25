package gregtech.machine.flux;

import gregtech.energy.EnergyType;

/**
 * What Redstone Flux is worth, and how much of it moves. Free of Minecraft classes, so that unit tests can check the numbers.
 *
 * <p>Whatever does not divide evenly is lost and never made up.
 */
public final class FluxExchange {
    /** The original's {@code RF_PER_EU}, which holds for strokes as well. */
    public static final long FLUX_PER_UNIT = 4;

    private FluxExchange() {}

    /**
     * What one packet is worth to a machine that only knows flux, or 0 if it is of no use there. Pistons give flux too, but
     * only when they push, so half of it is lost.
     */
    static long fluxPerPacket(EnergyType type, long size) {
        if (size <= 0) return 0;
        return switch (type) {
            case FLUX -> size;
            case PISTON -> size * FLUX_PER_UNIT;
            default -> 0;
        };
    }

    /** How much flux to offer for these packets. Other mods count with smaller numbers. */
    static int offer(long fluxPerPacket, long packets) {
        return packets >= Integer.MAX_VALUE / fluxPerPacket ? Integer.MAX_VALUE : (int) (fluxPerPacket * packets);
    }

    /** How many packets are gone after so much flux was taken. A packet is gone even if only a part of it was. */
    static long packetsUsed(long taken, long fluxPerPacket, long packets) {
        return Math.min(packets, Math.ceilDiv(Math.max(0, taken), fluxPerPacket));
    }

    /**
     * How many packets go into a store of something that has no packet size worth speaking of, so none are too small.
     *
     * @param size always positive
     */
    public static long accepted(long stored, long capacity, long size, long packets) {
        if (stored >= capacity || size <= 0 || packets <= 0) return 0;
        return Math.min(packets, Math.ceilDiv(capacity - stored, size));
    }
}
