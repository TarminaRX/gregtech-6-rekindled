package gregtech.block;

import gregtech.material.MaterialAmount;

import java.util.List;

/** The shapes that every rock of this mod comes in. Their order is that of the damage values in the original. */
public enum RockShape {
    STONE("stone", "", ""),
    COBBLESTONE("cobblestone", "", " Cobblestone"),
    MOSSY_COBBLESTONE("mossy_cobblestone", "Mossy ", " Cobblestone"),
    BRICKS("bricks", "", " Bricks"),
    CRACKED_BRICKS("cracked_bricks", "Cracked ", " Bricks"),
    MOSSY_BRICKS("mossy_bricks", "Mossy ", " Bricks"),
    CHISELED("chiseled", "Chiseled ", ""),
    SMOOTH("smooth", "Smooth ", ""),
    /** Bricks with an iron rod in them. */
    REINFORCED_BRICKS("reinforced_bricks", "Reinforced ", " Bricks"),
    /** Bricks that give a redstone signal. */
    REDSTONE_BRICKS("redstone_bricks", "Redstoned ", " Bricks"),
    TILES("tiles", "", " Tiles"),
    SMALL_TILES("small_tiles", "Small ", " Tiles"),
    SMALL_BRICKS("small_bricks", "Small ", " Bricks"),
    WINDMILL_TILES_A("windmill_tiles_a", "", " Windmill Tiles A"),
    WINDMILL_TILES_B("windmill_tiles_b", "", " Windmill Tiles B"),
    SQUARE_BRICKS("square_bricks", "", " Square Bricks");

    private static final long ROCK_IN_A_BLOCK = 9;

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

    /** Whether the ground consists of it. Creatures only spawn on these. */
    public boolean isNatural() {
        return ordinal() <= MOSSY_COBBLESTONE.ordinal();
    }

    /** Whether there is nothing in it but the rock, so that it can stand for it when something is made of stone. */
    public boolean isPure() {
        return this != REINFORCED_BRICKS && this != REDSTONE_BRICKS;
    }

    public boolean isMossy() {
        return this == MOSSY_COBBLESTONE || this == MOSSY_BRICKS;
    }

    /** Rough enough for mushrooms. */
    public boolean isRough() {
        return isNatural() || this == CRACKED_BRICKS || this == MOSSY_BRICKS;
    }

    /** What moss makes of it, or the shape itself if moss does not grow there. */
    public RockShape withMoss() {
        return switch (this) {
            case COBBLESTONE -> MOSSY_COBBLESTONE;
            case BRICKS, CRACKED_BRICKS -> MOSSY_BRICKS;
            default -> this;
        };
    }

    /** What fire leaves of it. */
    public RockShape withoutMoss() {
        return switch (this) {
            case MOSSY_COBBLESTONE -> COBBLESTONE;
            case MOSSY_BRICKS -> BRICKS;
            default -> this;
        };
    }

    /** What a crucible gets out of it. The rod and the redstone in it count as well. */
    public List<MaterialAmount> contents(String rock, long amount) {
        MaterialAmount stone = new MaterialAmount(rock, amount);
        long others = amount / ROCK_IN_A_BLOCK;
        return switch (this) {
            case REINFORCED_BRICKS -> List.of(stone, new MaterialAmount("Iron", others / 2));
            case REDSTONE_BRICKS -> List.of(stone, new MaterialAmount("Redstone", others));
            default -> List.of(stone);
        };
    }

    public RockShape chiseled() {
        return switch (this) {
            case STONE -> SMOOTH;
            case BRICKS -> CRACKED_BRICKS;
            case CRACKED_BRICKS -> COBBLESTONE;
            case MOSSY_BRICKS -> MOSSY_COBBLESTONE;
            case SMOOTH -> CHISELED;
            case TILES, SMALL_BRICKS, SQUARE_BRICKS -> SMALL_TILES;
            case WINDMILL_TILES_A -> WINDMILL_TILES_B;
            case WINDMILL_TILES_B -> WINDMILL_TILES_A;
            default -> this;
        };
    }

    public RockShape filed() {
        return switch (this) {
            case STONE -> SMOOTH;
            case BRICKS -> SMALL_BRICKS;
            case TILES, SMALL_BRICKS, SQUARE_BRICKS -> SMALL_TILES;
            case WINDMILL_TILES_A -> WINDMILL_TILES_B;
            case WINDMILL_TILES_B -> WINDMILL_TILES_A;
            default -> this;
        };
    }

    /** What a hit with a hammer makes of a block in the world. Stone stays, because the hammer is for prospecting there. */
    public RockShape hammered() {
        return switch (this) {
            case STONE, COBBLESTONE, MOSSY_COBBLESTONE, REINFORCED_BRICKS, REDSTONE_BRICKS -> this;
            case CRACKED_BRICKS, SMOOTH -> COBBLESTONE;
            default -> CRACKED_BRICKS;
        };
    }
}
