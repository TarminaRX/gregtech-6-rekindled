package gregtech.pipe.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Which way items take through a network of pipes. Free of Minecraft classes, so that unit tests can compare it with the
 * original.
 *
 * <p>Every pipe has a step size, and the way to a pipe is as long as the steps of all pipes up to it, itself included.
 * Items go to the nearest pipe that has a place for them. Restrictive pipes are a hundred times as long as others.
 */
public final class ItemRouting {
    /** A pipe that items can stop at. */
    public interface Stop<S extends Stop<S>> {
        long stepSize();

        /** Whether anything may pass at the moment. Full pipes are as good as not there. */
        boolean hasCapacity();

        /** Counts one stack that passes. */
        void count();

        void forEachConnected(Consumer<S> action);
    }

    /** @param found keeps those with the same distance in the order in which they were found */
    private record Step<S>(S stop, long distance, long found) {}

    /** Walks through a network from the nearest pipe to the farthest. Looks no further than it is asked for. */
    private static final class Walk<S extends Stop<S>> {
        private final PriorityQueue<Step<S>> open =
                new PriorityQueue<>(Comparator.<Step<S>>comparingLong(Step::distance).thenComparingLong(Step::found));
        private final Map<S, Long> distances = new HashMap<>();
        private long found;

        Walk(S start) {
            reach(start, 0);
        }

        private void reach(S stop, long distanceBefore) {
            long distance = distanceBefore + stop.stepSize();
            Long known = distances.get(stop);
            if (known != null && known <= distance || !stop.hasCapacity()) return;
            distances.put(stop, distance);
            open.add(new Step<>(stop, distance, found++));
        }

        /** The next one, or null after the last. */
        S next() {
            while (!open.isEmpty()) {
                Step<S> step = open.remove();
                if (distances.get(step.stop) != step.distance) continue;
                step.stop.forEachConnected(neighbour -> reach(neighbour, step.distance));
                return step.stop;
            }
            return null;
        }
    }

    private ItemRouting() {}

    /** All pipes that items can get to, the nearest first. */
    static <S extends Stop<S>> List<S> byDistance(S start) {
        List<S> stops = new ArrayList<>();
        Walk<S> walk = new Walk<>(start);
        for (S stop = walk.next(); stop != null; stop = walk.next()) stops.add(stop);
        return stops;
    }

    /**
     * Sends stacks out of a pipe until it is empty or nobody takes any more. As in the original, a stack counts for all pipes
     * that are nearer than its goal, whether they are on the way or not.
     *
     * @param isEmpty whether there is nothing left to send
     * @param deliver moves one stack out of the network at a stop, and says whether it could
     * @return whether anything was sent
     */
    public static <S extends Stop<S>> boolean send(S start, BooleanSupplier isEmpty, Predicate<S> deliver) {
        boolean hasSent = false;
        // As soon as one of the pipes is full there may be another way.
        for (boolean looksAgain = true; looksAgain && !isEmpty.getAsBoolean() && start.hasCapacity();) {
            looksAgain = false;
            List<S> passed = new ArrayList<>();
            Walk<S> walk = new Walk<>(start);
            for (S stop = walk.next(); stop != null && !looksAgain && !isEmpty.getAsBoolean(); stop = looksAgain ? null : walk.next()) {
                passed.add(stop);
                while (!looksAgain && !isEmpty.getAsBoolean() && stop.hasCapacity() && deliver.test(stop)) {
                    hasSent = true;
                    for (S pipe : passed) {
                        pipe.count();
                        if (!pipe.hasCapacity()) looksAgain = true;
                    }
                }
            }
        }
        return hasSent;
    }
}
