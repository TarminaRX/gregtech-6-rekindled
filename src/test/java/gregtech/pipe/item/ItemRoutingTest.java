package gregtech.pipe.item;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the way of items with the original's own code, written down here without Minecraft. */
class ItemRoutingTest {
    private static final class Pipe implements ItemRouting.Stop<Pipe> {
        private final int number;
        private final long stepSize;
        private final int capacity;
        private final List<Pipe> connected = new ArrayList<>();
        private int used;

        private Pipe(int number, long stepSize, int capacity) {
            this.number = number;
            this.stepSize = stepSize;
            this.capacity = capacity;
        }

        @Override
        public long stepSize() {
            return stepSize;
        }

        @Override
        public boolean hasCapacity() {
            return used < capacity;
        }

        @Override
        public void count() {
            used++;
        }

        @Override
        public void forEachConnected(Consumer<Pipe> action) {
            connected.forEach(action);
        }
    }

    /** {@code ITileEntityItemPipe.Util.scanPipes} of the original. */
    private static Map<Pipe, Long> scan(Pipe pipe, Map<Pipe, Long> map, long step) {
        step += pipe.stepSize;
        if (pipe.hasCapacity() && (map.get(pipe) == null || map.get(pipe) > step)) {
            map.put(pipe, step);
            for (Pipe next : pipe.connected) scan(next, map, step);
        }
        return map;
    }

    private static List<Pipe> sorted(Map<Pipe, Long> map) {
        return map.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
    }

    /** {@code MultiTileEntityPipeItem.onServerTickPre} of the original. */
    private static void sendLikeTheOriginal(Pipe start, BooleanSupplier isEmpty, Predicate<Pipe> deliver) {
        for (boolean temp = true; temp && !isEmpty.getAsBoolean() && start.hasCapacity();) {
            temp = false;
            List<Pipe> list = new ArrayList<>();
            for (Pipe pipe : sorted(scan(start, new HashMap<>(), 0))) {
                if (temp) break;
                list.add(pipe);
                while (!temp && !isEmpty.getAsBoolean() && pipe.hasCapacity() && deliver.test(pipe)) {
                    for (Pipe passed : list) {
                        passed.used++;
                        if (!passed.hasCapacity()) temp = true;
                    }
                }
            }
        }
    }

    /** Every pipe has a step size of its own, so that no two ways are equally long and the order is certain. */
    private static List<Pipe> network(long seed) {
        Random random = new Random(seed);
        List<Pipe> pipes = new ArrayList<>();
        int size = 2 + random.nextInt(9);
        for (int i = 0; i < size; i++) pipes.add(new Pipe(i, (1L << i) + 5000 * random.nextInt(3), 1 + random.nextInt(4)));
        for (int i = 1; i < size; i++) connect(pipes.get(i), pipes.get(random.nextInt(i)));
        for (int loops = random.nextInt(4); loops > 0; loops--) connect(pipes.get(random.nextInt(size)), pipes.get(random.nextInt(size)));
        return pipes;
    }

    private static void connect(Pipe first, Pipe second) {
        if (first == second || first.connected.contains(second)) return;
        first.connected.add(second);
        second.connected.add(first);
    }

    @Test
    void theOrderOfPipesIsThatOfTheOriginal() {
        for (int seed = 0; seed < 2000; seed++) {
            Pipe start = network(seed).getFirst();
            Map<Pipe, Long> distances = scan(start, new HashMap<>(), 0);
            List<Long> expected = distances.values().stream().sorted().toList();
            List<Pipe> actual = ItemRouting.byDistance(start);
            assertEquals(expected, actual.stream().map(distances::get).toList(), "seed " + seed);
        }
    }

    @Test
    void stacksTakeTheSameWaysAndFillTheSamePipes() {
        for (int seed = 0; seed < 5000; seed++) {
            List<List<Integer>> results = new ArrayList<>();
            for (boolean original : new boolean[] {true, false}) {
                List<Pipe> pipes = network(seed);
                Random random = new Random(~seed);
                int[] room = pipes.stream().mapToInt(pipe -> random.nextInt(4)).toArray();
                int[] stacks = {1 + random.nextInt(9)};
                List<Integer> result = new ArrayList<>();
                Predicate<Pipe> deliver = pipe -> {
                    if (room[pipe.number] == 0) return false;
                    room[pipe.number]--;
                    stacks[0]--;
                    result.add(pipe.number);
                    return true;
                };
                if (original) sendLikeTheOriginal(pipes.getFirst(), () -> stacks[0] == 0, deliver);
                else ItemRouting.send(pipes.getFirst(), () -> stacks[0] == 0, deliver);
                pipes.forEach(pipe -> result.add(pipe.used));
                results.add(result);
            }
            assertEquals(results.getFirst(), results.getLast(), "seed " + seed);
        }
    }

    @Test
    void restrictivePipesAreTheLastChoice() {
        Pipe start = new Pipe(0, 10, 9);
        Pipe restrictive = new Pipe(1, 1000, 9);
        connect(start, restrictive);
        Pipe last = start;
        for (int i = 2; i < 50; i++) {
            Pipe next = new Pipe(i, 10, 9);
            connect(last, next);
            last = next;
        }
        List<Pipe> order = ItemRouting.byDistance(start);
        assertEquals(50, order.size());
        assertEquals(restrictive, order.getLast());
        assertEquals(order.stream().sorted(Comparator.comparingInt(pipe -> pipe.number == 1 ? 99 : pipe.number)).toList(), order);
    }

    @Test
    void bandwidthIsCountedForWholeSeconds() {
        Bandwidth bandwidth = new Bandwidth(2);
        bandwidth.use(39);
        assertTrue(bandwidth.isLeft(39));
        bandwidth.use(39);
        assertFalse(bandwidth.isLeft(39));
        assertTrue(bandwidth.isLeft(40));
        assertEquals(0, bandwidth.used(40));
    }

    @Test
    void theMonkeyWrenchGoesThroughAllFourSettings() {
        List<SideSwitch> settings = new ArrayList<>();
        SideSwitch setting = SideSwitch.OPEN;
        for (int i = 0; i < 5; i++, setting = setting.next()) settings.add(setting);
        assertEquals(List.of(new SideSwitch(false, false), new SideSwitch(false, true), new SideSwitch(true, false),
                new SideSwitch(true, true), new SideSwitch(false, false)), settings);
    }
}
