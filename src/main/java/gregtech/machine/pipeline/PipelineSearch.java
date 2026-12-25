package gregtech.machine.pipeline;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/**
 * Follows a long distance pipeline to its other end. Free of Minecraft classes; positions are numbers whose meaning only
 * the {@link Surroundings} know.
 */
final class PipelineSearch {
    /** What the search has to know about the world. */
    interface Surroundings {
        /** Whether the pipeline goes on here. All of its blocks are of the same kind. */
        boolean isPipe(long pos);

        /** Whether there is another end of the same kind here. */
        boolean isEnd(long pos);

        /** The position in front of an end, which is where things come out of a pipeline. */
        long inFrontOf(long end);

        /** @param side from 0 to 5 */
        long neighbour(long pos, int side);
    }

    /**
     * @param isFound whether there is an end that the pipeline leads into from the front
     * @param end     where that is
     * @param seen    all positions where a change may lead to another result
     */
    record Result(boolean isFound, long end, LongSet seen) {}

    private static final int SIDES = 6;

    private PipelineSearch() {}

    /** @param start where the pipeline should begin, right behind the end that is asking */
    static Result from(long start, Surroundings world) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongOpenHashSet pipes = new LongOpenHashSet();
        // Ends that the pipeline only touched so far. It may reach their front later.
        LongOpenHashSet touched = new LongOpenHashSet();
        seen.add(start);
        LongArrayList current = new LongArrayList();
        current.add(start);
        while (!current.isEmpty()) {
            LongArrayList next = new LongArrayList();
            for (long pos : current) {
                if (world.isPipe(pos)) {
                    pipes.add(pos);
                    for (int side = 0; side < SIDES; side++) {
                        long neighbour = world.neighbour(pos, side);
                        if (seen.add(neighbour)) next.add(neighbour);
                    }
                } else if (world.isEnd(pos)) {
                    if (pipes.contains(world.inFrontOf(pos))) return result(true, pos, seen, touched);
                    touched.add(pos);
                    seen.remove(pos);
                }
            }
            current = next;
        }
        return result(false, start, seen, touched);
    }

    private static Result result(boolean isFound, long end, LongOpenHashSet seen, LongOpenHashSet touched) {
        seen.addAll(touched);
        return new Result(isFound, end, seen);
    }
}
