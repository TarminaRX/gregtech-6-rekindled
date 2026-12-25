package gregtech.machine.electric;

import gregtech.machine.processing.PacketLimits;

/**
 * What happens to a packet of electricity on its way through a long distance wire. Free of Minecraft classes, so that unit tests
 * can check the numbers.
 *
 * @param input    what the first transformer takes
 * @param voltage  the most that the wire carries
 * @param distance how many blocks away the other end is
 * @param output   what the second transformer gives
 */
record LongDistanceLine(PacketLimits input, long voltage, long distance, PacketLimits output) {
    /** Where a packet ends up. */
    enum Fate {
        ARRIVES,
        /** It stays where it is. */
        REFUSED,
        /** It is gone, and nothing else happens. */
        LOST,
        /** It is gone and was too much for the first transformer. */
        TOO_STRONG_FOR_INPUT,
        /** It is gone, and so is the wire. */
        BURNS_WIRE,
        /** It is gone and was too much for the second transformer. */
        TOO_STRONG_FOR_OUTPUT
    }

    /** Even the shortest wire takes this much. */
    private static final long SMALLEST_LOSS = 64;
    /** Longer ones lose an eighth of an EU per block. */
    private static final long BLOCKS_PER_LOSS = 8;

    /** How big a packet still is at the other end. */
    long arriving(long size) {
        return Math.max(0, size - Math.max(SMALLEST_LOSS, distance / BLOCKS_PER_LOSS));
    }

    /** @param size without its sign */
    Fate fateOf(long size) {
        if (size < input.minimum()) return Fate.LOST;
        if (size > input.maximum()) return Fate.TOO_STRONG_FOR_INPUT;
        if (size > voltage) return Fate.BURNS_WIRE;
        long left = arriving(size);
        if (left <= 0 || left < output.minimum()) return Fate.REFUSED;
        return left > output.maximum() ? Fate.TOO_STRONG_FOR_OUTPUT : Fate.ARRIVES;
    }
}
