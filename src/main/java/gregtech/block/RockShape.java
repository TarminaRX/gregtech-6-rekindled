package gregtech.block;

/** The natural shapes of this mod's rocks. The original has 13 more, such as bricks and tiles. */
public enum RockShape {
    STONE("stone", "", ""),
    COBBLESTONE("cobblestone", "", " Cobblestone"),
    MOSSY_COBBLESTONE("mossy_cobblestone", "Mossy ", " Cobblestone");

    private final String path;
    private final String before;
    private final String after;

    RockShape(String path, String before, String after) {
        this.path = path;
        this.before = before;
        this.after = after;
    }

    /** The first part of block identifiers and texture names. It ends up in saved worlds, so it must not change. */
    public String path() {
        return path;
    }

    public String englishName(String rock) {
        return before + rock + after;
    }

    /** The damage value it had in the original. */
    public int originalMeta() {
        return ordinal();
    }
}
