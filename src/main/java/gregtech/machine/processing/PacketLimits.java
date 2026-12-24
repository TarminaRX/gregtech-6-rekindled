package gregtech.machine.processing;

/** The sizes of energy packets that a machine can handle. */
public record PacketLimits(long minimum, long recommended, long maximum) {
    /** The original's rule: half the recommended size is the least that works, and twice that size the most. */
    public static PacketLimits around(long recommended) {
        return new PacketLimits(recommended / 2, recommended, recommended * 2);
    }
}
