package gregtech.block.tree;

import java.util.List;

/**
 * A tree of the original, as data. Blocks, models, names, drops, tags, recipes and generation all follow from it.
 *
 * @param name            last part of every identifier, which ends up in saved worlds
 * @param englishName     how its sapling, log and beam are called
 * @param leavesName      how its leaves are called
 * @param plankName       how its planks and slabs are called
 * @param material        name of the wood, for the parts that can be made of it
 * @param leavesRangeSide how far from a log leaves survive to the sides
 * @param leavesRangeDown how far below the leaves that log may be. Leaves are never lower than their log
 * @param drops           what its leaves give
 * @param originals       where to find it in exported recipes
 * @param generation      where it grows by itself
 * @param shape           what it looks like when it is grown
 */
public record TreeType(String name, String englishName, String leavesName, String plankName, String material,
                       int leavesRangeSide, int leavesRangeDown, LeafDrops drops, Originals originals,
                       Generation generation, TreeShape shape) {

    /**
     * What leaves give without shears. Chances are for one in 50 leaves and get better with fortune.
     *
     * @param saplings how many out of 50 give a sapling
     * @param hasStick whether two out of 50 of the others give a stick of its wood
     * @param fruit    path of an item that two out of 50 give, whatever else they do, or empty
     */
    public record LeafDrops(double saplings, boolean hasStick, String fruit) {
        static final LeafDrops SAPLINGS = new LeafDrops(1, false, "");
        static final LeafDrops SAPLINGS_AND_STICKS = new LeafDrops(1, true, "");
    }

    /**
     * Blocks of the original hold up to eight kinds of wood each.
     *
     * @param foliageKind damage value of leaves and saplings. 8 more stands for leaves that can decay and saplings that
     *                    are about to grow
     * @param logKind     damage value of an upright log or beam. The other two directions and the one with bark all
     *                    around come in steps of 4
     * @param plankKind   damage value of planks and slabs
     * @param plankNumber place of its planks in the list that panels, bookshelves and crates for bottles follow
     */
    public record Originals(String leaves, String sapling, int foliageKind, String log, String beam, int logKind,
                            String planks, String slab, int plankKind, int plankNumber) {
        /** Fireproof blocks are blocks of their own with the same damage values. */
        public static final String FIREPROOF = ".fireproof";
        private static final String PREFIX = "gregtech:gt.block.";

        /** @param pair the two groups of four that share leaves and saplings, such as "cd", or empty for the first */
        static Originals of(String pair, int foliageKind, String group, int logKind, String planks, int plankKind, int plankNumber) {
            return new Originals(PREFIX + "leaves" + pair, PREFIX + "sapling" + pair, foliageKind, PREFIX + "log." + group,
                    PREFIX + "beam." + group, logKind, PREFIX + planks, PREFIX + planks + ".slab.0", plankKind, plankNumber);
        }
    }

    /**
     * @param rarity          one in so many chunks gets a try. That needs a biome it likes anywhere in the chunk
     * @param biomes          identifiers of these biomes
     * @param avoided         biomes that must not be in the same chunk
     * @param rarityElsewhere one in so many chunks of any other biome counts as well, or 0 for none
     */
    public record Generation(int rarity, List<String> biomes, List<String> avoided, int rarityElsewhere) {
        Generation(int rarity, List<String> biomes) {
            this(rarity, biomes, List.of(), 0);
        }
    }
}
