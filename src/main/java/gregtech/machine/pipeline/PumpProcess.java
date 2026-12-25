package gregtech.machine.pipeline;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * How a pump clears a body of fluid: layer by layer from the far side, so that what is left never flows back. Free of
 * Minecraft classes, so that unit tests can give it any sea they like.
 *
 * <p>Heavy fluids are pumped from the top and light ones from the bottom. When it has looked at a whole layer and finds the
 * same fluid on the other side of it, it goes on there instead.
 */
public final class PumpProcess {
    record Spot(int x, int y, int z) {
        Spot offset(int byX, int byY, int byZ) {
            return new Spot(x + byX, y + byY, z + byZ);
        }
    }

    interface Surroundings {
        /** Where the pump begins, right in front of it. */
        Spot front();

        /**
         * Decides which fluid is pumped from now on.
         *
         * @return 1 if it lies on the ground, -1 if it floats under the ceiling, or 0 if there is none
         */
        int choose();

        /** Whether a spot has any of that fluid, flowing or not. */
        boolean isPumped(Spot spot);

        /** Takes the fluid out of the world and into the tank. Returns how much it was, or -1 if that is impossible. */
        int remove(Spot spot);

        /** Whether the last bucket is still there. */
        boolean isTankFull();

        /** It was too much, again and again. With the original's default settings this only makes a noise. */
        void overcharge();
    }

    static final long ENERGY_NEEDED = 8192;
    private static final long ENERGY_PER_BUCKET = 2048;
    private static final long LEAST_ENERGY = 16;
    private static final int BUCKET = 1000;
    private static final int RANGE = 64;
    private static final int TICKS_BETWEEN_SEARCHES = 3000;
    private static final int TICKS_AFTER_LAYER = 20;
    private static final int FORGIVEN_OVERLOADS = 100;
    private static final int TICKS_BETWEEN_RECOVERIES = 600;
    private static final int FIRST_RECOVERY = 5;

    private final long smallestPacket;
    private final long largestPacket;
    /** The spots at the edge of what is known of the layer. */
    private List<Spot> edge = new ArrayList<>();
    /** What is left of the layer, the farthest last. */
    private final List<Spot> layer = new ArrayList<>();
    private final Set<Spot> checked = new HashSet<>();
    private int direction;
    private int ticksUntilSearch;
    private long energy;
    private int overloads;
    private long ticks;
    private boolean active;

    /** @param input the size of the packets that it is made for */
    PumpProcess(long input) {
        smallestPacket = input / 2;
        largestPacket = input * 2;
    }

    long energy() {
        return energy;
    }

    void load(long energy) {
        this.energy = energy;
    }

    boolean isActive() {
        return active;
    }

    /** Whether it knows of anything to pump. */
    boolean hasFound() {
        return !layer.isEmpty();
    }

    /** After it was turned, it has to start anew. */
    void forget() {
        ticksUntilSearch = 1;
        clear();
    }

    private void clear() {
        edge.clear();
        layer.clear();
        checked.clear();
    }

    long insert(long size, long packets, boolean simulate, Surroundings surroundings) {
        long strength = Math.abs(size);
        if (strength == 0) return 0;
        // Too weak to move anything, but gone all the same.
        if (strength < smallestPacket) return packets;
        if (strength > largestPacket) {
            if (!simulate) overload(surroundings);
            return packets;
        }
        if (energy >= ENERGY_NEEDED) return 0;
        long used = Math.min(packets, Math.ceilDiv(ENERGY_NEEDED - energy, strength));
        if (!simulate) energy += used * strength;
        return used;
    }

    private void overload(Surroundings surroundings) {
        if (overloads < FORGIVEN_OVERLOADS) {
            overloads++;
            energy = 0;
        } else {
            surroundings.overcharge();
        }
    }

    /** @param canRecover whether it has been still for a while */
    void tick(boolean isSwitchedOn, boolean canRecover, Surroundings surroundings) {
        if (++ticks % TICKS_BETWEEN_RECOVERIES == FIRST_RECOVERY && canRecover && overloads > 0) overloads--;
        ticksUntilSearch--;
        active = isSwitchedOn && energy >= ENERGY_NEEDED && !surroundings.isTankFull();
        if (!active) return;
        if (!edge.isEmpty()) {
            spread(surroundings);
            ticksUntilSearch = TICKS_BETWEEN_SEARCHES;
        } else if (ticksUntilSearch < 0) {
            begin(surroundings);
            ticksUntilSearch = TICKS_BETWEEN_SEARCHES;
        } else if (layer.isEmpty()) {
            ticksUntilSearch = Math.min(ticksUntilSearch, TICKS_AFTER_LAYER);
        } else if (!pump(layer.removeLast(), surroundings)) {
            ticksUntilSearch = 0;
        }
    }

    private void begin(Surroundings surroundings) {
        clear();
        direction = surroundings.choose();
        if (direction == 0) energy--;
        else check(surroundings.front(), surroundings);
    }

    private void check(Spot spot, Surroundings surroundings) {
        if (!checked.add(spot) || !surroundings.isPumped(spot)) return;
        layer.add(spot);
        edge.add(spot);
    }

    private void spread(Surroundings surroundings) {
        Spot front = surroundings.front();
        List<Spot> known = edge;
        edge = new ArrayList<>();
        for (Spot spot : known) {
            Spot beyond = spot.offset(0, direction, 0);
            if (surroundings.isPumped(beyond)) {
                clear();
                check(beyond, surroundings);
                return;
            }
            if (spot.x < front.x + RANGE) check(spot.offset(1, 0, 0), surroundings);
            if (spot.x > front.x - RANGE) check(spot.offset(-1, 0, 0), surroundings);
            if (spot.z < front.z + RANGE) check(spot.offset(0, 0, 1), surroundings);
            if (spot.z > front.z - RANGE) check(spot.offset(0, 0, -1), surroundings);
        }
    }

    /** @return false if something is not as it was, so that it has to look again */
    private boolean pump(Spot spot, Surroundings surroundings) {
        if (!surroundings.isPumped(spot)) return false;
        int amount = surroundings.remove(spot);
        energy -= Math.max(LEAST_ENERGY, Math.ceilDiv(Math.max(0, amount) * ENERGY_PER_BUCKET, BUCKET));
        if (amount < 0 || surroundings.isPumped(spot.offset(0, direction, 0))) return false;
        // Surrounded by fluid? Then there is more than it knows of.
        return !(surroundings.isPumped(spot.offset(1, 0, 0)) && surroundings.isPumped(spot.offset(-1, 0, 0))
                && surroundings.isPumped(spot.offset(0, 0, 1)) && surroundings.isPumped(spot.offset(0, 0, -1)));
    }
}
