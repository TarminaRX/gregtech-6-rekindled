package gregtech.cover;

/** A block entity with a setting from 0 to 15, for selector covers. What it means is up to the block. */
public interface Adjustable {
    int HIGHEST = 15;
    int UNKNOWN = -1;

    void adjust(int setting);

    /** Whether there is anything to set. Some machines share a block entity with others that have a setting. */
    default boolean isAdjustable() {
        return true;
    }

    /** What it is set to, or {@link #UNKNOWN}. Then selectors show what they set it to last. */
    default int setting() {
        return UNKNOWN;
    }
}
