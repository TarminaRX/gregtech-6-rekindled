package gregtech.machine.electric;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/**
 * Follows a long distance wire to its other end and counts the blocks. Free of Minecraft classes; positions are numbers whose
 * meaning only the {@link Surroundings} know.
 */
final class LongDistanceSearch {
    /** What the search has to know about the world. */
    interface Surroundings {
        /** Whether the wire goes on here. All of its blocks are of the same kind. */
        boolean isWire(long pos);

        /** Whether there is another transformer here. */
        boolean isEnd(long pos);

        /** The position in front of a transformer, where its wire has to arrive. */
        long inFrontOf(long end);

        /** @param side from 0 to 5 */
        long neighbour(long pos, int side);
    }

    /**
     * @param isFound  whether there is a transformer that the wire leads into from the front
     * @param end      where that is
     * @param distance blocks between the first piece of wire and the end, on the shortest way
     * @param wires    all of the wire that was seen until then
     * @param seen     all positions where a change may lead to another result
     */
    record Result(boolean isFound, long end, long distance, LongSet wires, LongSet seen) {}

    private static final int SIDES = 6;

    private LongDistanceSearch() {}

    /** @param start where the wire should begin, right behind the transformer that is asking */
    static Result from(long start, Surroundings world) {
        LongOpenHashSet checked = new LongOpenHashSet();
        LongOpenHashSet wires = new LongOpenHashSet();
        LongOpenHashSet seen = new LongOpenHashSet();
        checked.add(start);
        LongArrayList current = LongArrayList.of(start);
        for (long distance = 0; !current.isEmpty(); distance++) {
            LongArrayList next = new LongArrayList();
            for (long pos : current) {
                seen.add(pos);
                if (world.isWire(pos)) {
                    wires.add(pos);
                    for (int side = 0; side < SIDES; side++) {
                        long neighbour = world.neighbour(pos, side);
                        if (checked.add(neighbour)) next.add(neighbour);
                    }
                } else if (world.isEnd(pos)) {
                    if (wires.contains(world.inFrontOf(pos))) return new Result(true, pos, distance, wires, seen);
                    // The wire only touched it so far. It may reach its front later.
                    checked.remove(pos);
                }
            }
            current = next;
        }
        return new Result(false, start, 0, wires, seen);
    }
}
