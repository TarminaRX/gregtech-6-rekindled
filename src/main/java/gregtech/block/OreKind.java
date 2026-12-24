package gregtech.block;

/** The ways an ore can sit in the ground. */
public enum OreKind {
    NORMAL("ore", 0),
    /** The rubble that is left after mining a rock ore. */
    BROKEN("broken_ore", 1),
    /** Scattered around the world. Gives a few crushed pieces or gems right away. */
    SMALL("small_ore", 1);

    private final String path;
    private final int levelsEasier;

    OreKind(String path, int levelsEasier) {
        this.path = path;
        this.levelsEasier = levelsEasier;
    }

    /** The first part of block identifiers. Those end up in saved worlds, so it must not change. */
    public String path() {
        return path;
    }

    /** By how much the tool may be worse than for a normal ore. */
    int levelsEasier() {
        return levelsEasier;
    }
}
