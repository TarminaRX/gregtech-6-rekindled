package gregtech.machine.electric;

import gregtech.machine.electric.LongDistanceLine.Fate;
import gregtech.machine.processing.PacketLimits;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What long distance transformers do with a packet, compared with the original's own code, and how they find each other. */
class LongDistanceLineTest {
    private static final long[] V = {8, 32, 128, 512, 2048, 8192, 32768, 131072, 524288};

    /** The original's {@code doEnergyInjection} and {@code doInject}. */
    private static Fate original(long aSize, long mInput, long mThroughput, long mDistance, long mOutput) {
        if (aSize < mInput / 2) return Fate.LOST;
        if (aSize > mInput * 2) return Fate.TOO_STRONG_FOR_INPUT;
        if (aSize > mThroughput) return Fate.BURNS_WIRE;
        aSize = Math.max(0, aSize - Math.max(64, mDistance / 8));
        if (aSize <= 0 || aSize < mOutput / 2) return Fate.REFUSED;
        return aSize > mOutput * 2 ? Fate.TOO_STRONG_FOR_OUTPUT : Fate.ARRIVES;
    }

    @Test
    void everyPacketMeetsTheFateOfTheOriginal() {
        Random random = new Random(10064);
        Map<Fate, Integer> seen = new HashMap<>();
        for (int i = 0; i < 200_000; i++) {
            long input = V[4 + random.nextInt(5)];
            long output = V[4 + random.nextInt(5)];
            long wire = 2 * V[4 + random.nextInt(5)];
            long distance = random.nextLong(1, 40_000);
            long size = random.nextLong(1, input * 5 / 2);
            LongDistanceLine line = new LongDistanceLine(PacketLimits.around(input), wire, distance, PacketLimits.around(output));
            Fate fate = line.fateOf(size);
            assertEquals(original(size, input, wire, distance, output), fate);
            seen.merge(fate, 1, Integer::sum);
            assertTrue(line.arriving(size) <= Math.max(0, size - 64));
        }
        assertEquals(Fate.values().length, seen.size(), seen.toString());
    }

    @Test
    void aWireLosesAnEighthOfAVoltPerBlock() {
        assertEquals(2048 - 64, line(1).arriving(2048));
        assertEquals(2048 - 64, line(512).arriving(2048));
        assertEquals(2048 - 65, line(520).arriving(2048));
        assertEquals(0, line(100_000).arriving(2048));
    }

    private static LongDistanceLine line(long distance) {
        return new LongDistanceLine(PacketLimits.around(2048), 4096, distance, PacketLimits.around(2048));
    }

    /** Positions are {@code x + 100 * y}. A transformer looks to the west. */
    private static LongDistanceSearch.Result search(long start, LongSet wires, LongSet ends) {
        return LongDistanceSearch.from(start, new LongDistanceSearch.Surroundings() {
            @Override
            public boolean isWire(long pos) {
                return wires.contains(pos);
            }

            @Override
            public boolean isEnd(long pos) {
                return ends.contains(pos);
            }

            @Override
            public long inFrontOf(long end) {
                return end - 1;
            }

            @Override
            public long neighbour(long pos, int side) {
                return pos + new long[] {1, -1, 100, -100, 10_000, -10_000}[side];
            }
        });
    }

    @Test
    void theShortestWayCounts() {
        // Straight along, and a detour that arrives later.
        LongSet wires = LongSet.of(1, 2, 3, 4, 101, 201, 202, 203, 204, 104);
        LongDistanceSearch.Result result = search(1, wires, LongSet.of(5));
        assertTrue(result.isFound());
        assertEquals(5, result.end());
        assertEquals(4, result.distance());
    }

    @Test
    void theWireHasToArriveInFront() {
        // It first touches the transformer at 103 from below, and reaches its front on a detour.
        LongDistanceSearch.Result touched = search(1, LongSet.of(1, 2, 3), LongSet.of(103));
        assertFalse(touched.isFound());
        assertTrue(touched.seen().contains(103));
        LongDistanceSearch.Result found = search(1, LongSet.of(1, 2, 3, 102), LongSet.of(103));
        assertTrue(found.isFound());
        assertEquals(103, found.end());
        assertFalse(search(1, LongSet.of(2, 3), LongSet.of(4)).isFound(), "It has to begin right behind the first one");
    }
}
