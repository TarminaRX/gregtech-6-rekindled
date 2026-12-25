package gregtech.machine.multiblock.process;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargeBoilerProcessTest {
    static List<Traces.Run> runs() {
        return Traces.of("boiler");
    }

    private static final class World implements LargeBoilerProcess.Surroundings {
        final Random random;
        final boolean distilled;
        final long[] takes = new long[LargeBoilerProcess.OUTLETS];
        final long[] taken = new long[LargeBoilerProcess.OUTLETS];
        long water;
        boolean complete = true;
        boolean exploded;

        World(long seed, boolean distilled) {
            random = new Random(seed);
            this.distilled = distilled;
        }

        @Override
        public long water() {
            return water;
        }

        @Override
        public void useWater(long amount) {
            water -= amount;
        }

        @Override
        public boolean leavesLimescale() {
            return water > 0 && !distilled;
        }

        @Override
        public int random(int bound) {
            return random.nextInt(bound);
        }

        @Override
        public long fill(int outlet, long steam, boolean simulate) {
            long amount = Math.min(takes[outlet] - taken[outlet], steam);
            if (!simulate) taken[outlet] += amount;
            return amount;
        }

        @Override
        public boolean isComplete() {
            return complete;
        }

        @Override
        public void explode() {
            exploded = true;
        }
    }

    @ParameterizedTest
    @MethodSource("runs")
    void everyTickMatchesTheOriginal(Traces.Run run) {
        run.header().number();
        long seed = run.header().number();
        long output = run.header().number();
        World world = new World(seed, run.header().flag());
        LargeBoilerProcess boiler = new LargeBoilerProcess(output);
        boiler.load(0, output * 10_000 / 2 - 5 * output, 10_000);
        for (Traces.Columns tick : run.ticks()) {
            long heat = tick.number();
            if (heat > 0) boiler.process().addHeat(heat);
            world.water += tick.number();
            world.complete = tick.flag();
            for (int i = 0; i < world.takes.length; i++) world.takes[i] = tick.number();
            java.util.Arrays.fill(world.taken, 0);
            world.exploded = false;
            boiler.tick(world);

            String message = tick.toString();
            assertEquals(tick.number(), boiler.process().heat(), message);
            assertEquals(tick.number(), world.water, message);
            assertEquals(tick.number(), boiler.process().steam(), message);
            assertEquals(tick.number(), boiler.process().efficiency(), message);
            assertEquals(tick.number(), boiler.process().gauge(), message);
            assertArrayEquals(new long[] {tick.number(), tick.number(), tick.number(), tick.number(), tick.number()}, world.taken, message);
            assertEquals(Float.parseFloat(tick.text()), world.exploded ? boiler.explosionStrength() : 0, message);
        }
    }

    @Test
    void itExplodesHarderThanASmallOne() {
        LargeBoilerProcess boiler = new LargeBoilerProcess(262_144);
        assertEquals(3, boiler.explosionStrength());
        boiler.load(0, 2_500_000_000L, 10_000);
        assertEquals(52, boiler.explosionStrength());
        assertTrue(boiler.isDangerousToRemove());
    }
}
