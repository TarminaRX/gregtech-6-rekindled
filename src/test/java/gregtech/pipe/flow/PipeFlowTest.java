package gregtech.pipe.flow;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The numbers follow from MultiTileEntityPipeFluid.distribute in the original. */
class PipeFlowTest {
    private static final String STEAM = "steam";

    /** Always puts new targets last. */
    private final PipeFlow<String> flow = new PipeFlow<>(bound -> bound - 1);

    @Test
    void nextPipeGetsHalf() {
        PipeTank<String> source = tank(1000, 100);
        PipeTank<String> target = tank(1000, 0);
        assertEquals(50, run(source, target));
        assertEquals(50, source.amount());
        assertEquals(STEAM, target.content());
    }

    /** 101 in two parts is 51 each, so the source is left with less than its targets. */
    @Test
    void sharesAreRoundedUp() {
        PipeTank<String> source = tank(1000, 101);
        PipeTank<String> target = tank(1000, 0);
        run(source, target);
        assertEquals(50, source.amount());
        assertEquals(51, target.amount());

        source = tank(1000, 1);
        target = tank(1000, 0);
        run(source, target);
        assertTrue(source.isEmpty());
        assertEquals(1, target.amount());
    }

    /** 7 in five parts, one of them for the source, is 2 each. The last target has to make do with what is left. */
    @Test
    void lastTargetGetsTheRest() {
        PipeTank<String> source = tank(1000, 7);
        List<PipeTank<String>> targets = List.of(tank(1000, 0), tank(1000, 0), tank(1000, 0), tank(1000, 0));
        flow.start(source);
        targets.forEach(flow::addPipe);
        assertEquals(7, flow.finish(source));
        assertEquals(List.of(2L, 2L, 2L, 1L), targets.stream().map(PipeTank::amount).toList());
    }

    /** What the targets contain already counts for the share: (90 + 30 + 0) / 3 = 40. */
    @Test
    void levelsEvenOut() {
        PipeTank<String> source = tank(1000, 90);
        PipeTank<String> half = tank(1000, 30);
        PipeTank<String> empty = tank(1000, 0);
        assertEquals(50, run(source, half, empty));
        assertEquals(List.of(40L, 40L, 40L), List.of(source.amount(), half.amount(), empty.amount()));
    }

    /** Both get 500 of 1000. Then nothing is above half full any more. */
    @Test
    void pressureOnlyPushesWhatIsAboveHalfFull() {
        PipeTank<String> source = tank(1000, 1000);
        PipeTank<String> target = tank(1000, 0);
        assertEquals(500, run(source, target));

        // The share is (1000 + 960) / 2 = 980, which moves 20. The 480 above half full push on, as far as they fit.
        source = tank(1000, 1000);
        target = tank(1000, 960);
        assertEquals(40, run(source, target));
        assertEquals(1000, target.amount());
        assertEquals(960, source.amount());
    }

    @Test
    void smallPipesTakeNoMoreThanFits() {
        PipeTank<String> source = tank(1000, 900);
        PipeTank<String> target = tank(100, 0);
        assertEquals(100, run(source, target));
        assertEquals(800, source.amount());
    }

    /** Pipes come first: 5 / 3 = 2 for the pipe, 2 for the tank, and 1 stays. */
    @Test
    void machinesGetAnEqualShareAfterPipes() {
        PipeTank<String> source = tank(1000, 5);
        PipeTank<String> pipe = tank(1000, 0);
        List<Long> offers = new ArrayList<>();
        flow.start(source);
        flow.addOutlet((kind, amount, forReal) -> {
            assertTrue(forReal);
            assertEquals(2, pipe.amount());
            offers.add(amount);
            return amount;
        });
        flow.addPipe(pipe);
        assertEquals(4, flow.finish(source));
        assertEquals(List.of(2L), offers);
        assertEquals(1, source.amount());
    }

    /** A single machine never gets more than half per tick, and pressure does not reach it. */
    @Test
    void machinesNeverGetTheSurplus() {
        PipeTank<String> source = tank(1000, 1000);
        flow.start(source);
        flow.addOutlet((kind, amount, forReal) -> amount);
        assertEquals(500, flow.finish(source));
    }

    @Test
    void nothingFlowsWithoutTargets() {
        PipeTank<String> source = tank(1000, 1000);
        flow.start(source);
        assertEquals(0, flow.finish(source));
        assertEquals(1000, source.amount());
    }

    /** An infinity pipe holds 24 billion, which is more than an int can count. */
    @Test
    void largeAmountsDoNotOverflow() {
        PipeTank<String> source = tank(24_000_000_000L, 24_000_000_000L);
        PipeTank<String> target = tank(24_000_000_000L, 0);
        assertEquals(12_000_000_000L, run(source, target));
        assertEquals(12_000_000_000L, target.amount());
    }

    @Test
    void nothingIsLostOrCreated() {
        Random random = new Random(6);
        PipeFlow<String> randomFlow = new PipeFlow<>(random::nextInt);
        for (int round = 0; round < 20_000; round++) {
            PipeTank<String> source = tank(1 + random.nextInt(2000), random.nextInt(2000));
            if (source.isEmpty()) continue;
            List<PipeTank<String>> pipes = new ArrayList<>();
            long[] taken = {0};
            long before = source.amount();
            randomFlow.start(source);
            for (int side = random.nextInt(6); side >= 0; side--) {
                if (random.nextBoolean()) {
                    int limit = random.nextInt(300);
                    randomFlow.addOutlet((kind, amount, forReal) -> {
                        long accepted = Math.min(amount, limit);
                        taken[0] += accepted;
                        return accepted;
                    });
                    continue;
                }
                PipeTank<String> pipe = tank(1 + random.nextInt(2000), random.nextInt(2000));
                if (pipe.amount() >= source.amount()) continue;
                before += pipe.amount();
                pipes.add(pipe);
                randomFlow.addPipe(pipe);
            }
            long sourceBefore = source.amount();
            long moved = randomFlow.finish(source);
            assertEquals(sourceBefore - moved, source.amount());
            assertEquals(before, source.amount() + taken[0] + pipes.stream().mapToLong(PipeTank::amount).sum());
            assertTrue(pipes.stream().allMatch(pipe -> pipe.amount() <= pipe.capacity()));
        }
    }

    @Test
    void tanksHoldOneKindAtATime() {
        PipeTank<String> tank = tank(100, 60);
        assertEquals(0, tank.add("water", 10));
        assertEquals(40, tank.add(STEAM, 50));
        assertEquals(100, tank.remove(1000));
        assertEquals(0, tank.add("water", 0));
        assertTrue(tank.isEmpty());
        assertEquals(10, tank.add("water", 10));
    }

    private long run(PipeTank<String> source, PipeTank<?>... targets) {
        flow.start(source);
        for (PipeTank<?> target : targets) {
            @SuppressWarnings("unchecked")
            PipeTank<String> pipe = (PipeTank<String>) target;
            flow.addPipe(pipe);
        }
        return flow.finish(source);
    }

    private static PipeTank<String> tank(long capacity, long amount) {
        PipeTank<String> tank = new PipeTank<>(capacity);
        tank.set(STEAM, amount);
        return tank;
    }
}
