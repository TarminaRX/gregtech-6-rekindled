package gregtech.machine.reactor;

import org.jetbrains.annotations.Nullable;

import java.util.function.IntFunction;

/**
 * The inside of a reactor core with one or four rods, and its two tanks.
 *
 * <p>Once a second, rods send neutrons to their neighbours, also into the next core. How many are on a rod after that
 * decides for a second how much heat it gives in each tick, and how fast it wears. The heat turns coolant into hot
 * coolant. If there is not enough of one or no room for the other, the core melts down and all rods are gone.
 *
 * <p>In every tick, call {@link #sendNeutrons} for all cores and only then {@link #react} for all of them. Both take the
 * same time, which counts ticks.
 *
 * <pre>
 * Slots from above, north is up:   0 2
 *                                  1 3
 * </pre>
 */
public final class ReactorProcess {
    /** A side of a core. Neighbours only touch there. */
    public enum Side {
        NORTH(2, 0), SOUTH(1, 3), WEST(0, 1), EAST(3, 2);

        /** The slots next to it, seen from outside: the left one and the right one. */
        private final int left;
        private final int right;

        Side(int left, int right) {
            this.left = left;
            this.right = right;
        }
    }

    /** What is next to a core. An extender can turn neighbours around. */
    public interface Neighbours {
        /** Null if there is no core. */
        @Nullable Neighbour at(Side side);
    }

    /** @param side the side of the other core that is touched */
    public record Neighbour(ReactorProcess core, Side side) {}

    public static final int SLOTS = 4;
    public static final int TICKS_PER_SECOND = 20;
    public static final int TANK_CAPACITY = 64_000;
    /** The last tick of a second, so that sensors and clocks that look at full seconds see the new numbers. */
    private static final int END_OF_SECOND = 19;
    private static final int STEAM_EXPANSION = 160;
    private static final int NEUTRONS_PER_STRENGTH = 256;

    private final IntFunction<RodType> types;
    private final Rod[] rods;
    /** Neutrons on each rod. New ones come in at the end of a second and the old ones go in the tick before. */
    final int[] neutrons = new int[SLOTS];
    /** Those that count in this tick. */
    final int[] lastNeutrons = new int[SLOTS];
    long energy;
    private long heatOfLastTick;
    private boolean running;
    private boolean stopped;
    private int mode;

    private @Nullable Coolant coolant;
    private long coolantAmount;
    private @Nullable String hotFluid;
    private long hotAmount;

    /**
     * @param slots 1 or 4
     * @param types finds rods by their number in the original
     */
    public ReactorProcess(int slots, IntFunction<RodType> types) {
        this.rods = new Rod[slots];
        this.types = types;
    }

    // Neutrons

    /** First half of a tick: rods send neutrons to each other. */
    public void sendNeutrons(long time, Neighbours neighbours) {
        if (!isEndOfSecond(time) || stopped) return;
        if (isSmall()) {
            // A single rod touches both rods of a larger neighbour, and gives half to each.
            int sent = Math.ceilDiv(emission(0), 2);
            boolean areModerated = sendsModerated(0);
            if (sent == 0 && !areModerated) return;
            for (Side side : Side.values()) {
                Neighbour neighbour = neighbours.at(side);
                if (neighbour == null) continue;
                neutrons[0] += neighbour.core.reflect(neighbour.side.left, sent, areModerated);
                neutrons[0] += neighbour.core.reflect(neighbour.side.right, sent, areModerated);
            }
            return;
        }
        Neighbour north = neighbours.at(Side.NORTH);
        Neighbour south = neighbours.at(Side.SOUTH);
        Neighbour west = neighbours.at(Side.WEST);
        Neighbour east = neighbours.at(Side.EAST);
        send(0, 1, 2, north, true, west, false);
        send(1, 0, 3, south, false, west, true);
        send(2, 0, 3, north, false, east, true);
        send(3, 1, 2, south, true, east, false);
    }

    /** @param isLeft whether the slot that the neutrons get to is on the left side of the neighbour */
    private void send(int slot, int inner, int otherInner, @Nullable Neighbour first, boolean isLeft, @Nullable Neighbour second, boolean isSecondLeft) {
        int sent = emission(slot);
        boolean areModerated = sendsModerated(slot);
        if (sent == 0 && !areModerated) return;
        neutrons[slot] += reflect(inner, sent, areModerated);
        neutrons[slot] += reflect(otherInner, sent, areModerated);
        if (first != null) neutrons[slot] += first.core.reflect(isLeft ? first.side.left : first.side.right, sent, areModerated);
        if (second != null) neutrons[slot] += second.core.reflect(isSecondLeft ? second.side.left : second.side.right, sent, areModerated);
    }

    private int emission(int slot) {
        if (isActive(slot)) return rods[slot].emit(this, slot);
        neutrons[slot] = 0;
        return 0;
    }

    private boolean sendsModerated(int slot) {
        return isActive(slot) && rods[slot].isModerated();
    }

    private int reflect(int touchedSlot, int incoming, boolean areModerated) {
        int slot = isSmall() ? 0 : touchedSlot;
        return isActive(slot) ? rods[slot].reflect(this, slot, incoming, areModerated) : 0;
    }

    // Heat

    /**
     * Second half of a tick: rods react to the neutrons on them, and the coolant takes the heat away.
     *
     * @return whether the core melted down
     */
    public boolean react(long time) {
        boolean isEndOfSecond = isEndOfSecond(time);
        if (isEndOfSecond) {
            if (isSmall()) {
                neutrons[0] += neutrons[1] + neutrons[2] + neutrons[3];
                neutrons[1] = neutrons[2] = neutrons[3] = 0;
            }
            for (Rod rod : rods) if (rod != null) rod.updateModeration();
        }
        System.arraycopy(neutrons, 0, lastNeutrons, 0, SLOTS);
        running = radiation() != 0;

        long before = energy;
        for (int slot = 0; slot < rods.length; slot++) {
            if (Math.floorMod(time, TICKS_PER_SECOND) == END_OF_SECOND - 1) neutrons[slot] -= lastNeutrons[slot];
            if (isActive(slot) && rods[slot].react(this, slot, isEndOfSecond)) running = true;
        }
        heatOfLastTick = Math.ceilDiv(energy - before, coolant == null ? 1 : coolant.heatDivider());
        energy = before + heatOfLastTick;
        if (energy <= 0 || cool() || isEmpty()) return false;
        for (int slot = 0; slot < rods.length; slot++) rods[slot] = null;
        return true;
    }

    /** @return whether that worked */
    private boolean cool() {
        if (coolant == null) return heatOfLastTick <= 0;
        long used = energy / coolant.heatPerLitre();
        if (coolantAmount < used || !fillHot(coolant.hotFluid(), used * coolant.expansion())) return false;
        energy -= used * coolant.heatPerLitre();
        setCoolant(coolant, coolantAmount - used);
        return true;
    }

    private boolean fillHot(String fluid, long amount) {
        if (amount <= 0) return true;
        if (hotFluid != null && !hotFluid.equals(fluid) || hotAmount + amount > hotCapacity(fluid)) return false;
        setHot(fluid, hotAmount + amount);
        return true;
    }

    /** How strong the radiation is right at the core. It loses one for each block of distance. */
    public int radiation() {
        return Math.ceilDiv(lastNeutrons[0] + lastNeutrons[1] + lastNeutrons[2] + lastNeutrons[3], NEUTRONS_PER_STRENGTH);
    }

    private static boolean isEndOfSecond(long time) {
        return Math.floorMod(time, TICKS_PER_SECOND) == END_OF_SECOND;
    }

    static int clamp(long value) {
        return (int) Math.clamp(value, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    // Rods

    RodType typeOf(int number) {
        return types.apply(number);
    }

    private boolean isSmall() {
        return rods.length == 1;
    }

    /** Whether there is a rod that is not switched off. */
    public boolean isActive(int slot) {
        return !isOff(slot) && rods[slot] != null;
    }

    /** Whether rods can be put into a slot and taken out by machines. */
    public boolean isOff(int slot) {
        return stopped || !isSmall() && (mode & 1 << slot) != 0;
    }

    public int slots() {
        return rods.length;
    }

    @Nullable Rod rod(int slot) {
        return rods[slot];
    }

    void setRod(int slot, @Nullable Rod rod) {
        rods[slot] = rod;
    }

    private boolean isEmpty() {
        for (Rod rod : rods) if (rod != null) return false;
        return true;
    }

    // What others see and change

    public int neutrons(int slot) {
        return lastNeutrons[slot];
    }

    public long allNeutrons() {
        long sum = 0;
        for (int count : lastNeutrons) sum += count;
        return sum;
    }

    /** How many neutrons all rods together bear without wearing faster. */
    public int maximumNeutrons() {
        int sum = 0;
        for (Rod rod : rods) if (rod != null) sum += rod.maximum(coolant);
        return sum;
    }

    /** Heat that is left for the next tick. */
    public long energy() {
        return energy;
    }

    /** Heat that the last tick has made. */
    public long heatOfLastTick() {
        return heatOfLastTick;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isStopped() {
        return stopped;
    }

    public void setStopped(boolean stopped) {
        this.stopped = stopped;
    }

    /** One bit for every slot that is off. Smaller cores ignore it. */
    public int mode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    // Tanks

    public @Nullable Coolant coolant() {
        return coolant;
    }

    public long coolantAmount() {
        return coolantAmount;
    }

    public void setCoolant(@Nullable Coolant kind, long amount) {
        coolant = amount > 0 ? kind : null;
        coolantAmount = coolant == null ? 0 : amount;
    }

    /** The original's name of what came out, or null. */
    public @Nullable String hotFluid() {
        return hotFluid;
    }

    public long hotAmount() {
        return hotAmount;
    }

    public void setHot(@Nullable String fluid, long amount) {
        hotFluid = amount > 0 ? fluid : null;
        hotAmount = hotFluid == null ? 0 : amount;
    }

    /** Steam gets as much room as the water that it comes from. */
    public static long hotCapacity(@Nullable String fluid) {
        return Coolant.DISTILLED_WATER.hotFluid().equals(fluid) ? (long) TANK_CAPACITY * STEAM_EXPANSION : TANK_CAPACITY;
    }

    // Saving

    public void load(int[] neutrons, int[] lastNeutrons, long energy, boolean running) {
        System.arraycopy(neutrons, 0, this.neutrons, 0, Math.min(SLOTS, neutrons.length));
        System.arraycopy(lastNeutrons, 0, this.lastNeutrons, 0, Math.min(SLOTS, lastNeutrons.length));
        this.energy = energy;
        this.running = running;
    }

    public int[] savedNeutrons() {
        return neutrons.clone();
    }

    public int[] savedLastNeutrons() {
        return lastNeutrons.clone();
    }
}
