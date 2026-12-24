package gregtech.block.tree;

import java.util.List;

/**
 * A tree of the original, as data. Blocks, models, names, drops, tags, recipes and generation all follow from it.
 *
 * @param name            last part of every identifier, which ends up in saved worlds
 * @param englishName     how its sapling, leaves, log and beam are called
 * @param plankName       how its planks and slabs are called
 * @param material        name of the wood, for the parts that can be made of it
 * @param leavesRangeSide how far from a log leaves survive to the sides
 * @param leavesRangeDown how far below the leaves that log may be. Leaves are never lower than their log
 * @param originals       where to find it in exported recipes
 * @param generation      where it grows by itself
 * @param shape           what it looks like when it is grown
 */
public record TreeType(String name, String englishName, String plankName, String material, int leavesRangeSide, int leavesRangeDown,
                       Originals originals, Generation generation, TreeShape shape) {

    /**
     * Blocks of the original hold up to eight kinds of wood each.
     *
     * @param foliageKind damage value of leaves and saplings. 8 more stands for leaves that can decay and saplings that
     *                    are about to grow
     * @param logKind     damage value of an upright log or beam. The other two directions and the one with bark all
     *                    around come in steps of 4
     * @param plankKind   damage value of planks and slabs
     */
    public record Originals(String leaves, String sapling, int foliageKind, String log, String beam, int logKind,
                            String planks, String slab, int plankKind) {}

    /**
     * @param rarity one in so many chunks gets a try. That needs a biome it likes anywhere in the chunk
     * @param biomes identifiers of these biomes
     */
    public record Generation(int rarity, List<String> biomes) {}
}
