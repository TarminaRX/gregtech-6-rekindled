package gregtech.machine.pipeline;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PipelineSearchTest {
    private static final int WIDTH = 1000;

    /** A flat world whose positions are x + 1000 z. */
    private static final class Map2 implements PipelineSearch.Surroundings {
        private final Set<Long> pipes = new HashSet<>();
        private final Map<Long, Long> fronts = new HashMap<>();

        @Override
        public boolean isPipe(long pos) {
            return pipes.contains(pos);
        }

        @Override
        public boolean isEnd(long pos) {
            return fronts.containsKey(pos);
        }

        @Override
        public long inFrontOf(long end) {
            return fronts.get(end);
        }

        @Override
        public long neighbour(long pos, int side) {
            return switch (side) {
                case 0 -> pos + 1;
                case 1 -> pos - 1;
                case 2 -> pos + WIDTH;
                case 3 -> pos - WIDTH;
                default -> -1;
            };
        }
    }

    private static Map2 line(int from, int to) {
        Map2 map = new Map2();
        for (long pos = from; pos <= to; pos++) map.pipes.add(pos);
        return map;
    }

    @Test
    void findsTheOtherEndFarAway() {
        Map2 map = line(5100, 5900);
        map.fronts.put(5901L, 5900L);
        PipelineSearch.Result result = PipelineSearch.from(5100, map);
        assertTrue(result.isFound());
        assertEquals(5901, result.end());
        assertTrue(result.seen().contains(5500L) && result.seen().contains(5500L + WIDTH));
    }

    @Test
    void anEndHasToFaceThePipeline() {
        Map2 map = line(5100, 5110);
        map.fronts.put(5111L, 5112L);
        PipelineSearch.Result result = PipelineSearch.from(5100, map);
        assertFalse(result.isFound());
        assertTrue(result.seen().contains(5111L), "It may be turned later");
    }

    /** The pipeline goes around an end and only then reaches its front. */
    @Test
    void anEndThatIsTouchedFirstIsStillFound() {
        Map2 map = line(5100, 5110);
        long end = 5105 + WIDTH;
        map.fronts.put(end, end + WIDTH);
        for (long pos : new long[] {5110 + WIDTH, 5110 + 2 * WIDTH, 5109 + 2 * WIDTH, 5108 + 2 * WIDTH, 5107 + 2 * WIDTH, 5106 + 2 * WIDTH, 5105 + 2 * WIDTH}) {
            map.pipes.add(pos);
        }
        PipelineSearch.Result result = PipelineSearch.from(5100, map);
        assertTrue(result.isFound());
        assertEquals(end, result.end());
    }
}
