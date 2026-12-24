package gregtech.pipe.flow;

import org.jetbrains.annotations.Nullable;

/**
 * Holds one kind of content up to a limit. Some pipes hold more than an {@code int} can count.
 *
 * @param <K> what kinds of content there are. Two are the same if they are equal
 */
public final class PipeTank<K> {
    private final long capacity;
    private @Nullable K content;
    private long amount;

    public PipeTank(long capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("A tank needs a capacity: " + capacity);
        this.capacity = capacity;
    }

    /** What is inside, or null if it is empty. */
    public @Nullable K content() {
        return content;
    }

    public long amount() {
        return amount;
    }

    public long capacity() {
        return capacity;
    }

    public boolean isEmpty() {
        return content == null;
    }

    public boolean contains(K kind) {
        return content != null && (content == kind || content.equals(kind));
    }

    /** How much of an offer would fit in. */
    public long room(K kind, long offered) {
        if (offered <= 0 || content != null && !contains(kind)) return 0;
        return Math.min(offered, capacity - amount);
    }

    /** Takes as much of an offer as fits in and returns how much that was. */
    public long add(K kind, long offered) {
        long added = room(kind, offered);
        if (added <= 0) return 0;
        if (content == null) content = kind;
        amount += added;
        return added;
    }

    /** Removes as much as there is, up to a limit, and returns how much that was. */
    public long remove(long wanted) {
        long removed = Math.clamp(wanted, 0, amount);
        amount -= removed;
        if (amount == 0) content = null;
        return removed;
    }

    /** Replaces everything inside, as when a saved world is loaded. */
    public void set(@Nullable K kind, long newAmount) {
        amount = kind == null ? 0 : Math.clamp(newAmount, 0, capacity);
        content = amount == 0 ? null : kind;
    }
}
