package gregtech.machine.multiblock.process;

import gregtech.machine.processing.PacketLimits;

/**
 * Keeps monsters from spawning around it. The more electricity it gets, the farther it reaches.
 *
 * <p><b>Electricity</b> goes in through all parts of the two lowest layers, which are the base of 5x5 without its
 * corners, and through the main block in the middle of the lower one, on every side. Nothing comes out.
 *
 * <p>Call {@link #tick} in every tick, whether the structure is complete or not. Energy is not saved.
 */
public final class VonDaGraaggProcess {
    /** What wires are told. Weaker packets are lost, but stronger ones do no harm. */
    public static final PacketLimits INPUT = new PacketLimits(256, 2_048, 4_096);
    /** How far above and below a spawning creature mossy cobblestone allows it to spawn all the same. */
    public static final int MOSSY_COBBLESTONE_REACH = 5;

    private static final long ENERGY_PER_BLOCK = 16;
    /** The original says 256, but does not get there. */
    private static final int FARTHEST = 255;
    private static final int RANGE_AFTER_LOADING = 256;

    private long energy;
    private int range = RANGE_AFTER_LOADING;

    public long energy() {
        return energy;
    }

    /** How far it reaches in blocks, along both horizontal axes. Height does not matter. */
    public int range() {
        return range;
    }

    /** It takes everything, even if it cannot use it. @return how many packets were used */
    public long insert(long size, long packets, boolean simulate) {
        long strength = Math.abs(size);
        if (strength == 0) return 0;
        if (strength >= INPUT.minimum() && !simulate) energy += strength * packets;
        return packets;
    }

    public void tick(boolean complete) {
        range = complete ? (int) Math.min(FARTHEST, Math.min(energy, INPUT.maximum()) / ENERGY_PER_BLOCK) : 0;
        energy = Math.max(0, energy - INPUT.maximum());
    }

    /**
     * Whether a place is in its reach. The original asks this for every creature that is about to spawn, but lets it
     * spawn if there is mossy cobblestone, of any kind of stone, up to {@link #MOSSY_COBBLESTONE_REACH} above or below.
     */
    public boolean covers(int distanceX, int distanceZ) {
        return range > 0 && Math.abs(distanceX) <= range && Math.abs(distanceZ) <= range;
    }
}
