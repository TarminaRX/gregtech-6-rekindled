package gregtech.cover;

/** A block entity with a setting from 0 to 15, for selector covers. What it means is up to the block. */
public interface Adjustable {
    int HIGHEST = 15;

    void adjust(int setting);
}
