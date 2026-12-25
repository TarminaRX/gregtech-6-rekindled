package gregtech.worldgen.dungeon;

/** Something that the original put into the world while building a dungeon, in its own words. */
public sealed interface OldPlacement {
    /** A block by its old name and damage value. Air is "minecraft:air". */
    record Block(String name, int meta) implements OldPlacement {}

    /**
     * One of the original's machines, by its number among them.
     *
     * @param side the side that it was placed against, 6 for none
     */
    record Machine(int id, int side, OldTag data) implements OldPlacement {}

    /** A block of the original that is made of a material, such as a crate of ingots or a block of raw ore. */
    record MaterialBlock(String name, String material) implements OldPlacement {}

    /** A flower pot with a plant in it, written as "name:meta", or empty. */
    record Pot(String plant) implements OldPlacement {}

    OldPlacement AIR = new Block("minecraft:air", 0);

    static Block block(String name, int meta) {
        return new Block(name, meta);
    }
}
