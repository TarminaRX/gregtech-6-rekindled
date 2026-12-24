package gregtech.wire.flow;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The way that current takes from one end of a network to all its consumers.
 *
 * <p>In the original, every packet walks through the network anew: along the first open side of each wire until there is
 * nothing left to visit, then back to the last branch. No block is visited twice, so in a loop one half of the wires gets
 * nothing. The order never changes unless somebody changes the wires, so this walks it once and remembers the result.
 * Sending something then only touches the consumers, and the wires that lead to one that took something.
 */
public final class WireRoute {
    /** One wire on the way. The numbers are places in the lists of wires and of consumers. */
    private static final class Stretch {
        final WireNode wire;
        final int parent;
        /** What a packet has lost once it is through this wire. */
        final long lossSoFar;
        final int firstConsumer;
        int lastConsumer;

        Stretch(WireNode wire, int parent, long lossSoFar, int firstConsumer) {
            this.wire = wire;
            this.parent = parent;
            this.lossSoFar = lossSoFar;
            this.firstConsumer = firstConsumer;
        }
    }

    /** A wire that is not finished yet. */
    private static final class Visit {
        final int stretch;
        final int cameFrom;
        int nextSide;

        Visit(int stretch, int cameFrom) {
            this.stretch = stretch;
            this.cameFrom = cameFrom;
        }
    }

    private final List<Stretch> stretches = new ArrayList<>();
    private final List<WireNode.Consumer> consumers = new ArrayList<>();
    /** For each consumer, the wire next to it. */
    private int[] lastStretches = new int[4];
    /** What was used up before it was the turn of each consumer. Kept, because it is needed every time. */
    private final long[] usedBefore;
    /** Packets that are too weak do not get everywhere, so a route only holds for voltages between these. */
    private long tooLow = 0;
    private long highest = Long.MAX_VALUE;
    private boolean valid = true;

    /**
     * Finds the way through a network.
     *
     * @param side    where the current enters the first wire
     * @param voltage without a sign
     */
    public WireRoute(WireNode first, int side, long voltage) {
        Set<Object> visited = new HashSet<>();
        Deque<Visit> unfinished = new ArrayDeque<>();
        visited.add(first);
        enter(first, side, -1, voltage, unfinished);
        while (!unfinished.isEmpty()) {
            Visit visit = unfinished.peek();
            if (visit.nextSide == WireNode.SIDES) {
                stretches.get(visit.stretch).lastConsumer = consumers.size() - 1;
                unfinished.pop();
                continue;
            }
            int next = visit.nextSide++;
            if (next == visit.cameFrom) continue;
            WireNode.Neighbour neighbour = stretches.get(visit.stretch).wire.neighbour(next);
            if (neighbour == null || !visited.add(neighbour.place())) continue;
            switch (neighbour) {
                case WireNode.Neighbour.Machine machine -> addConsumer(machine.consumer(), visit.stretch);
                case WireNode.Neighbour.Wire wire -> {
                    if (wire.side() >= 0) enter(wire.wire(), wire.side(), visit.stretch, voltage, unfinished);
                    // As in the original it counts as visited, even though it is closed on this side.
                    else wire.wire().remember(this);
                }
            }
        }
        usedBefore = new long[consumers.size()];
    }

    private void enter(WireNode wire, int side, int parent, long voltage, Deque<Visit> unfinished) {
        wire.remember(this);
        if (!wire.isReady()) return;
        long loss = wire.load().loss() + (parent < 0 ? 0 : stretches.get(parent).lossSoFar);
        if (voltage <= loss) {
            highest = Math.min(highest, loss);
            return;
        }
        tooLow = Math.max(tooLow, loss);
        stretches.add(new Stretch(wire, parent, loss, consumers.size()));
        unfinished.push(new Visit(stretches.size() - 1, side));
    }

    private void addConsumer(WireNode.Consumer consumer, int stretch) {
        if (consumers.size() == lastStretches.length) lastStretches = Arrays.copyOf(lastStretches, 2 * lastStretches.length);
        lastStretches[consumers.size()] = stretch;
        consumers.add(consumer);
    }

    /** Whether current of this voltage still takes this way. */
    public boolean holdsFor(long voltage) {
        return valid && voltage > tooLow && voltage <= highest;
    }

    public boolean isValid() {
        return valid;
    }

    /** Something about the wires has changed. */
    public void invalidate() {
        valid = false;
    }

    /**
     * Sends packets through the network.
     *
     * @param voltage can be negative, which only matters to some consumers
     * @return how many packets were used
     */
    public long send(long voltage, long packets, long now) {
        long strength = Math.abs(voltage);
        long used = 0;
        for (int i = 0; i < consumers.size(); i++) {
            usedBefore[i] = used;
            Stretch last = stretches.get(lastStretches[i]);
            long arriving = strength - last.lossSoFar;
            used += consumers.get(i).take(voltage < 0 ? -arriving : arriving, packets - used);
            if (used == 0) continue;

            // On the way back, every wire counts what went through it once nothing more can follow.
            boolean allUsed = used >= packets;
            for (Stretch stretch = last; allUsed || stretch.lastConsumer == i; stretch = stretches.get(stretch.parent)) {
                long carried = used - usedBefore[stretch.firstConsumer];
                if (carried > 0 && !stretch.wire.load().carry(strength - stretch.lossSoFar, carried, now)) {
                    if (stretch.wire.load().isBurning()) stretch.wire.burn();
                    used = packets;
                    allUsed = true;
                }
                if (stretch.parent < 0) break;
            }
            if (allUsed) return packets;
        }
        return used;
    }
}
