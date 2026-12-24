package gregtech.pipe.flow;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Decides how much flows out of a pipe in one tick, by the rules of the original:
 *
 * <ol>
 * <li>The pipe and all its targets get an equal share. For other pipes, what they already contain counts as well.
 * <li>Pipes are served before machines and tanks.
 * <li>If the pipe is still more than half full, the pressure pushes the surplus into the other pipes.
 * </ol>
 *
 * <p>Collect the targets between {@link #start} and {@link #finish}. One instance serves many pipes, one after another,
 * so that hundreds of them leave no garbage behind.
 *
 * @param <K> see {@link PipeTank}
 */
public final class PipeFlow<K> {
    /** Something at the end of a pipe that is not a pipe itself. */
    @FunctionalInterface
    public interface Outlet<K> {
        /** Offers an amount and returns how much was taken, or would be taken if it is not for real. */
        long offer(K kind, long amount, boolean forReal);
    }

    private static final int SIDES = 6;

    private final IntUnaryOperator random;
    private final List<PipeTank<K>> pipes = new ArrayList<>(SIDES);
    private final List<Outlet<K>> outlets = new ArrayList<>(SIDES);
    /** What is in the pipe and in all pipes next to it that take part. */
    private long total;

    /** @param random returns a random number from 0 up to, but not including, the given one */
    public PipeFlow(IntUnaryOperator random) {
        this.random = random;
    }

    public void start(PipeTank<K> source) {
        pipes.clear();
        outlets.clear();
        total = source.amount();
    }

    /** Adds a tank of another pipe. It has to be able to take the content of the source, and to contain less of it. */
    public void addPipe(PipeTank<K> pipe) {
        // A random order, because the last one gets what is left after rounding.
        pipes.add(random.applyAsInt(pipes.size() + 1), pipe);
        total += pipe.amount();
    }

    /** Adds a machine or tank that takes at least some of the content. */
    public void addOutlet(Outlet<K> outlet) {
        outlets.add(random.applyAsInt(outlets.size() + 1), outlet);
    }

    /** Lets the content of the source flow and returns how much of it did. */
    public long finish(PipeTank<K> source) {
        int targets = 1 + pipes.size() + outlets.size();
        if (targets == 1 || source.isEmpty()) return 0;
        long before = source.amount();
        long share = Math.ceilDiv(total, targets);
        for (int i = 0; i < pipes.size(); i++) pour(source, pipes.get(i), share - pipes.get(i).amount());
        for (int i = 0; i < outlets.size() && !source.isEmpty(); i++) {
            long offered = Math.min(share, source.amount());
            source.remove(outlets.get(i).offer(source.content(), offered, true));
        }
        if (!pipes.isEmpty()) {
            long surplus = (source.amount() - source.capacity() / 2) / pipes.size();
            for (int i = 0; i < pipes.size(); i++) pour(source, pipes.get(i), surplus);
        }
        return before - source.amount();
    }

    private static <K> void pour(PipeTank<K> source, PipeTank<K> target, long amount) {
        if (!source.isEmpty()) source.remove(target.add(source.content(), Math.min(amount, source.amount())));
    }
}
