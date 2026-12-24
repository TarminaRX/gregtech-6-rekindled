package gregtech.wire.flow;

import org.jetbrains.annotations.Nullable;

/** A piece of wire as a {@link WireRoute} sees it. Its sides are numbered in the order in which current tries them. */
public interface WireNode {
    int SIDES = 6;

    /**
     * What is on an open side.
     *
     * @param place stands for the block there, because no block is visited twice
     */
    sealed interface Neighbour {
        Object place();

        /** @param side the side of that wire which touches this one, or a negative number if it is closed */
        record Wire(WireNode wire, int side) implements Neighbour {
            @Override
            public Object place() {
                return wire;
            }
        }

        record Machine(Object place, Consumer consumer) implements Neighbour {}
    }

    /** Takes packets out of a wire. */
    interface Consumer {
        /** @return how many packets were used, from 0 to {@code packets} */
        long take(long voltage, long packets);
    }

    WireLoad load();

    /** One that was just built or loaded does not conduct until its first tick. */
    boolean isReady();

    /** What is on a side, or null if that side is closed. */
    @Nullable Neighbour neighbour(int side);

    /** The route ends to be right as soon as anything about this wire changes. */
    void remember(WireRoute route);

    /** It was overloaded too often. */
    void burn();
}
