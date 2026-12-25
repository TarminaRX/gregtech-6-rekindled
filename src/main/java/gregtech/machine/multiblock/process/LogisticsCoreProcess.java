package gregtech.machine.multiblock.process;

import gregtech.machine.processing.PacketLimits;

/**
 * The power, range and speed of a logistics core. What it moves, and in what order, is up to {@link gregtech.logistics.LogisticsPlan}.
 *
 * <p><b>Electricity</b> goes in through the edges and corners that are neither glass nor inside, see
 * {@code MultiTileEntityLogisticsCore}, and through the main block. The original's name for their role is
 * {@code ONLY_LOGISTICS & ONLY_ENERGY_IN}, which together lets both through.
 */
public final class LogisticsCoreProcess {
    /**
     * The processors inside. A versatile unit (18200) counts as one of each, and each of the others as four of its own
     * kind: logic 18201, control 18202, storage 18203 and conversion 18204. At least one of each kind is needed.
     *
     * @param logic      moves per second
     * @param control    how far it reaches
     * @param storage    not used for anything in the original, but costs energy
     * @param conversion how much each move can take along
     */
    public record Processors(int logic, int control, int storage, int conversion) {
        private static final int MOST_STORAGE = 108;

        public Processors {
            storage = Math.min(MOST_STORAGE, storage);
        }

        public boolean areEnough() {
            return logic > 0 && control > 0 && storage > 0 && conversion > 0;
        }

        /** How far from the centre of the core a connection may be, on each axis. */
        public int range() {
            return control + 2;
        }

        /** What it uses in every tick, besides moving things. */
        public long upkeep() {
            return BASE_UPKEEP + logic + control + storage + conversion;
        }

        /** The energy it has to have to move anything in a second. */
        public long energyToWork() {
            return BASE_ENERGY + logic * 64L * conversion;
        }

        /** It takes energy until it has more than this. */
        public long capacity() {
            return BASE_ENERGY + logic * 256L * conversion;
        }

        /** How much fluid one move can take along. For items, it is this many stacks. */
        public long litresPerMove() {
            return LITRES_PER_CONVERSION * conversion;
        }
    }

    public static final PacketLimits INPUT = new PacketLimits(256, 512, 1_024);
    /** What happens if a packet is too strong. */
    public static final int EXPLOSION_STRENGTH = 6;
    /** It moves things once in this many ticks, at the same time as all others. */
    public static final int TICKS_BETWEEN_MOVES = 20;

    private static final long BASE_UPKEEP = 20;
    private static final long BASE_ENERGY = 128;
    private static final long LITRES_PER_CONVERSION = 16_000;
    private static final long LITRES_PER_ENERGY = 250;

    private long energy;

    public void load(long energy) {
        this.energy = energy;
    }

    public long energy() {
        return energy;
    }

    /** @return how many packets were used. If one is stronger than {@link #INPUT} allows, the caller lets it explode */
    public long insert(Processors processors, long voltage, long packets, boolean simulate) {
        long strength = Math.abs(voltage);
        if (strength == 0) return 0;
        if (strength < INPUT.minimum()) return packets;
        if (energy > processors.capacity()) return 0;
        if (!simulate && strength <= INPUT.maximum()) energy += strength * packets;
        return packets;
    }

    /** Whether it can move things in this second. After that it does so even if it runs out of energy. */
    public boolean canWork(Processors processors) {
        return energy >= processors.energyToWork();
    }

    /** Pays for items that were moved. */
    public void payForItems(long items) {
        energy -= items;
    }

    /** Pays for a fluid that was moved. */
    public void payForFluid(long litres) {
        energy -= Math.ceilDiv(litres, LITRES_PER_ENERGY);
    }

    /** How many conversion processors a move of a fluid kept busy. */
    public static int conversionsUsed(long litres) {
        return (int) Math.ceilDiv(litres, LITRES_PER_CONVERSION);
    }

    /** At the end of every tick, whether it is complete or not. */
    public void payUpkeep(Processors processors) {
        energy = Math.max(0, energy - processors.upkeep());
    }

    /**
     * What a display for processors shows.
     *
     * @param used  how many were busy in the last second
     * @param steps 15 for its redstone signal and 10 for its picture
     * @return 0 for none, {@code steps} for all of them and something in between otherwise
     */
    public static int display(int used, int all, int steps) {
        if (used <= 0) return 0;
        if (used >= all) return steps;
        return steps - 1 - Math.clamp((all - used) * (steps - 1L) / all, 0, steps - 2);
    }
}
