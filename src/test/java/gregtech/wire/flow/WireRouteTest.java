package gregtech.wire.flow;

import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Builds the same networks for this port and for the original, and compares everything that happens in them. */
class WireRouteTest {
    private static final int[][] STEPS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** Takes only so much per tick, and only through some of its sides. */
    private static final class Machine implements OriginalWires.Machine {
        final int openSides;
        final long appetite;
        long room;
        long eaten;

        Machine(int openSides, long appetite) {
            this.openSides = openSides;
            this.appetite = appetite;
            this.room = appetite;
        }

        @Override
        public long doEnergyInjection(int side, long voltage, long amperage) {
            if ((openSides & 1 << side) == 0) return 0;
            long used = Math.min(room, amperage);
            room -= used;
            eaten = 31 * eaten + voltage * used;
            return used;
        }
    }

    private static final class Node implements WireNode {
        final WireLoad load;
        final Node[] wires = new Node[SIDES];
        final Machine[] machines = new Machine[SIDES];
        final boolean[] connected = new boolean[SIDES];
        boolean ready = true;
        boolean burning;

        Node(WireLoad load) {
            this.load = load;
            load.begin(0);
        }

        @Override
        public WireLoad load() {
            return load;
        }

        @Override
        public boolean isReady() {
            return ready;
        }

        @Override
        public @Nullable Neighbour neighbour(int side) {
            if (!connected[side]) return null;
            int opposite = side ^ 1;
            if (wires[side] != null) return new Neighbour.Wire(wires[side], wires[side].connected[opposite] ? opposite : -1);
            Machine machine = machines[side];
            return machine == null ? null : new Neighbour.Machine(machine,
                    (voltage, packets) -> machine.doEnergyInjection(opposite, voltage, packets));
        }

        @Override
        public void remember(WireRoute route) {}

        @Override
        public void burn() {
            burning = true;
        }
    }

    /** The same random blocks twice. */
    private static final class Network {
        static final int SIZE = 4;
        final OriginalWires.Wire[] originals = new OriginalWires.Wire[SIZE * SIZE * SIZE];
        final Node[] nodes = new Node[originals.length];
        final Machine[] originalMachines = new Machine[originals.length];
        final Machine[] machines = new Machine[originals.length];
        long now;

        Network(Random random) {
            OriginalWires.World world = (wire, side) -> {
                int next = neighbour(Arrays.asList(originals).indexOf(wire), side);
                return next < 0 ? null : originals[next] != null ? originals[next] : originalMachines[next];
            };
            for (int i = 0; i < originals.length; i++) {
                if (i > 0 && random.nextInt(5) == 0) {
                    int sides = random.nextInt(64);
                    long appetite = random.nextInt(4);
                    originalMachines[i] = new Machine(sides, appetite);
                    machines[i] = new Machine(sides, appetite);
                } else {
                    long voltage = 20 + random.nextInt(20);
                    long amperage = 1 + random.nextInt(12);
                    long loss = 1 + random.nextInt(4);
                    originals[i] = new OriginalWires.Wire(world, voltage, amperage, loss);
                    nodes[i] = new Node(new WireLoad(voltage, amperage, loss));
                    if (i > 0 && random.nextInt(30) == 0) {
                        originals[i].mTimer = Integer.MIN_VALUE;
                        nodes[i].ready = false;
                    }
                }
            }
            for (int i = 0; i < originals.length; i++) {
                if (nodes[i] == null) continue;
                for (int side = 0; side < 6; side++) {
                    // Many are open on one side only, which is what an open end in front of a wire looks like.
                    boolean open = random.nextInt(4) != 0;
                    originals[i].connected[side] = open;
                    nodes[i].connected[side] = open;
                    int next = neighbour(i, side);
                    if (next < 0) continue;
                    nodes[i].wires[side] = nodes[next];
                    nodes[i].machines[side] = machines[next];
                }
            }
        }

        private static int neighbour(int index, int side) {
            int x = index % SIZE + STEPS[side][0];
            int y = index / SIZE % SIZE + STEPS[side][1];
            int z = index / SIZE / SIZE + STEPS[side][2];
            boolean inside = x >= 0 && y >= 0 && z >= 0 && x < SIZE && y < SIZE && z < SIZE;
            return inside ? x + SIZE * (y + SIZE * z) : -1;
        }
    }

    /** With loops, branches, ends that are only open on one side, weak current and too much of it. */
    @Test
    void everythingIsAsInTheOriginal() {
        Random random = new Random(6);
        int sent = 0;
        int overloaded = 0;
        for (int round = 0; round < 3_000; round++) {
            Network network = new Network(random);
            for (int tick = 1; tick <= 12; tick++) {
                for (int i = 0; i < network.originals.length; i++) {
                    if (network.originals[i] != null) network.originals[i].onTick();
                    if (network.machines[i] == null) continue;
                    network.machines[i].room = network.machines[i].appetite;
                    network.originalMachines[i].room = network.machines[i].appetite;
                }
                for (int source = 0; source < 3; source++) {
                    int start = random.nextInt(network.nodes.length);
                    int side = random.nextInt(6);
                    if (network.nodes[start] == null || !network.nodes[start].connected[side]) continue;
                    long voltage = (random.nextBoolean() ? 1 : -1) * (1 + random.nextInt(45));
                    long packets = 1 + random.nextInt(9);
                    long expected = network.originals[start].doEnergyInjection(side, voltage, packets);
                    WireRoute route = new WireRoute(network.nodes[start], side, Math.abs(voltage));
                    assertTrue(route.holdsFor(Math.abs(voltage)));
                    assertEquals(expected, route.send(voltage, packets, tick), "round " + round);
                    if (expected > 0) sent++;
                }
                for (int i = 0; i < network.nodes.length; i++) {
                    if (network.machines[i] != null) assertEquals(network.originalMachines[i].eaten, network.machines[i].eaten);
                    if (network.nodes[i] == null) continue;
                    assertEquals(network.originals[i].mWattageLast, network.nodes[i].load.powerLastTick(tick));
                    assertEquals(network.originals[i].mBurnCounter, network.nodes[i].load.overloads(tick));
                    if (network.originals[i].mBurnCounter > 0) overloaded++;
                }
            }
        }
        assertTrue(sent > 10_000, sent + " times something arrived");
        assertTrue(overloaded > 10_000, overloaded + " wires had too much");
    }

    /** A remembered route may be used for another voltage exactly if walking anew would give the same one. */
    @Test
    void aRouteHoldsForSimilarVoltages() {
        Random random = new Random(7);
        int reused = 0;
        for (int round = 0; round < 2_000; round++) {
            Network network = new Network(random);
            if (!network.nodes[0].connected[1] && !network.nodes[0].connected[3]) continue;
            WireRoute route = new WireRoute(network.nodes[0], 0, 15);
            for (long voltage = 1; voltage < 40; voltage++) {
                if (!route.holdsFor(voltage)) continue;
                List<Long> arrivedHere = arrivals(network, route, voltage);
                assertEquals(arrivals(network, new WireRoute(network.nodes[0], 0, voltage), voltage), arrivedHere);
                if (voltage != 15) reused++;
            }
        }
        assertTrue(reused > 1_000, reused + " times");
    }

    private static List<Long> arrivals(Network network, WireRoute route, long voltage) {
        List<Long> arrivals = new ArrayList<>();
        for (Machine machine : network.machines) {
            if (machine == null) continue;
            machine.room = 1;
            machine.eaten = 0;
        }
        // In a tick of its own, because wires add up what goes through them.
        route.send(voltage, 1_000, ++network.now);
        for (Machine machine : network.machines) if (machine != null) arrivals.add(machine.eaten);
        return arrivals;
    }

    @Test
    void aWireBurnsAfterSixteenOverloads() {
        Node wire = new Node(new WireLoad(32, 1, 1));
        wire.connected[4] = true;
        wire.connected[5] = true;
        wire.machines[5] = new Machine(-1, 100);
        WireRoute route = new WireRoute(wire, 4, 32);
        for (int i = 1; i <= 15; i++) assertEquals(5, route.send(32, 5, i), "It uses up all of it");
        assertEquals(15, wire.load.overloads(16));
        assertFalse(wire.burning);
        assertEquals(1, route.send(32, 1, 16));
        assertEquals(15, wire.load.overloads(17), "One ampere is fine");
        route.send(32, 2, 17);
        assertTrue(wire.burning);
        // Another one that is left alone recovers.
        WireLoad load = new WireLoad(32, 1, 1);
        load.begin(100);
        load.carry(33, 1, 102);
        load.carry(33, 1, 103);
        assertEquals(2, load.overloads(612));
        assertEquals(1, load.overloads(613));
        assertEquals(0, load.overloads(2_000));
    }

    /** Thousands in a row must not be too many for the memory of a single call. */
    @Test
    void networksCanBeVeryLong() {
        Node first = new Node(new WireLoad(1_000_000, 1, 1));
        Node last = first;
        for (int i = 0; i < 100_000; i++) {
            Node next = new Node(new WireLoad(1_000_000, 1, 1));
            last.connected[5] = true;
            last.wires[5] = next;
            next.connected[4] = true;
            next.wires[4] = last;
            last = next;
        }
        last.connected[5] = true;
        last.machines[5] = new Machine(-1, 1);
        assertEquals(1, new WireRoute(first, 4, 200_000).send(200_000, 1, 1));
        assertEquals(200_000 - 100_001, last.machines[5].eaten);
    }
}
