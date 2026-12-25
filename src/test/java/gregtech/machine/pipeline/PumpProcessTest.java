package gregtech.machine.pipeline;

import gregtech.machine.pipeline.PumpProcess.Spot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PumpProcessTest {
    /** A lake of any shape. Everything in it is a source, and the tank is always emptied at once. */
    private static final class Lake implements PumpProcess.Surroundings {
        private final Set<Spot> fluid = new HashSet<>();
        private final List<Spot> pumped = new ArrayList<>();
        private final int direction;
        private Spot front = new Spot(0, 0, 0);
        private boolean isTankFull;
        private int noises;

        private Lake(int direction) {
            this.direction = direction;
        }

        private void add(int fromX, int toX, int fromY, int toY, int fromZ, int toZ) {
            for (int x = fromX; x <= toX; x++) for (int y = fromY; y <= toY; y++) for (int z = fromZ; z <= toZ; z++) fluid.add(new Spot(x, y, z));
        }

        @Override
        public Spot front() {
            return front;
        }

        @Override
        public int choose() {
            return fluid.contains(front) ? direction : 0;
        }

        @Override
        public boolean isPumped(Spot spot) {
            return fluid.contains(spot);
        }

        @Override
        public int remove(Spot spot) {
            fluid.remove(spot);
            pumped.add(spot);
            return 1000;
        }

        @Override
        public boolean isTankFull() {
            return isTankFull;
        }

        @Override
        public void overcharge() {
            noises++;
        }
    }

    private static void run(PumpProcess pump, Lake lake, int ticks) {
        for (int i = 0; i < ticks; i++) {
            pump.insert(32, 1000, false, lake);
            pump.tick(true, false, lake);
        }
    }

    @Test
    void emptiesALakeFromTheTop() {
        Lake lake = new Lake(1);
        lake.add(-4, 4, 0, 2, -4, 4);
        run(new PumpProcess(32), lake, 1000);
        assertEquals(9 * 9 * 3, lake.pumped.size() + lake.fluid.size());
        // It stands at the bottom, and what is above goes first.
        assertEquals(2, lake.pumped.getFirst().y());
        assertEquals(2, lake.pumped.get(80).y());
        assertTrue(lake.fluid.size() <= 2 * 81, lake.fluid.size() + " are left");
        lake.pumped.forEach(spot -> assertFalse(lake.fluid.contains(spot)));
    }

    @Test
    void theFarthestGoFirst() {
        Lake lake = new Lake(1);
        lake.add(0, 20, 0, 0, 0, 0);
        run(new PumpProcess(32), lake, 21 + 1 + 21);
        assertEquals(21, lake.pumped.size());
        for (int i = 0; i <= 20; i++) assertEquals(new Spot(20 - i, 0, 0), lake.pumped.get(i));
    }

    @Test
    void lightFluidsArePumpedFromBelow() {
        Lake lake = new Lake(-1);
        lake.add(0, 2, -3, 0, 0, 0);
        run(new PumpProcess(32), lake, 40);
        assertEquals(-3, lake.pumped.getFirst().y());
    }

    @Test
    void reachesSixtyFourBlocks() {
        Lake lake = new Lake(1);
        lake.add(-100, 100, 0, 0, 0, 0);
        run(new PumpProcess(32), lake, 400);
        assertEquals(new Spot(64, 0, 0).x(), lake.pumped.stream().mapToInt(Spot::x).max().orElseThrow());
        assertEquals(-64, lake.pumped.stream().mapToInt(Spot::x).min().orElseThrow());
    }

    @Test
    void everyBucketTakesEnergyAndRoom() {
        Lake lake = new Lake(1);
        lake.add(0, 0, 0, 0, 0, 0);
        PumpProcess pump = new PumpProcess(32);
        assertEquals(256, pump.insert(32, 1000, false, lake));
        assertEquals(8192, pump.energy());
        assertEquals(0, pump.insert(32, 1000, false, lake));
        lake.isTankFull = true;
        for (int i = 0; i < 10; i++) pump.tick(true, false, lake);
        assertEquals(1, lake.fluid.size());
        assertEquals(8192, pump.energy());
        lake.isTankFull = false;
        for (int i = 0; i < 10; i++) pump.tick(true, false, lake);
        assertEquals(0, lake.fluid.size());
        assertEquals(8192 - 2048, pump.energy());
        assertFalse(pump.isActive());
    }

    @Test
    void takesPacketsUpToTwiceItsSize() {
        Lake lake = new Lake(1);
        PumpProcess pump = new PumpProcess(32);
        assertEquals(5, pump.insert(15, 5, false, lake), "Too weak, but gone");
        assertEquals(0, pump.energy());
        assertEquals(2, pump.insert(-64, 2, false, lake), "The direction does not matter");
        assertEquals(128, pump.energy());
        for (int i = 0; i < 100; i++) assertEquals(1, pump.insert(65, 1, false, lake));
        assertEquals(0, pump.energy());
        assertEquals(0, lake.noises);
        pump.insert(65, 1, false, lake);
        assertEquals(1, lake.noises);
    }
}
