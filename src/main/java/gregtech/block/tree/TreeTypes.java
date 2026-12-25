package gregtech.block.tree;

import gregtech.block.tree.TreeType.Generation;
import gregtech.block.tree.TreeType.LeafDrops;
import gregtech.block.tree.TreeType.Originals;

import java.util.List;
import java.util.stream.Stream;

/**
 * All trees. To add another one, write its {@link TreeShape} and a line here, and run {@code import_tree_textures.py}.
 *
 * <p>The numbers are from {@code BlockTreeLeavesAB}, {@code BlockTreeLeavesCD} and {@code Loader_Worldgen}, and the biomes
 * from {@code CS}. {@code tree-biomes.json} has them as the original's own code sees them.
 */
public final class TreeTypes {
    /** Snowy mountains count as mountains and as snow, for ores as well. */
    private static final List<String> MOUNTAINS = biomes("windswept_hills", "windswept_gravelly_hills", "windswept_forest", "stony_shore",
            "cherry_grove", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks", "stony_peaks");
    private static final List<String> JUNGLES = biomes("jungle", "sparse_jungle", "bamboo_jungle");
    private static final List<String> SWAMPS = biomes("swamp", "mangrove_swamp");
    /** Taiga, mega taiga and cold taiga with their hills. */
    private static final List<String> TAIGAS = biomes("taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "snowy_taiga", "grove");
    private static final List<String> PLAINS = biomes("plains", "sunflower_plains", "meadow");
    private static final List<String> WOODS = biomes("forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest");
    private static final List<String> FROZEN = biomes("frozen_river", "snowy_plains", "ice_spikes", "snowy_taiga",
            "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks");

    public static final TreeType RUBBER = new TreeType("rubber", "Rubber", "Rubber", "Rubberwood", "WoodRubber", 2, 2, LeafDrops.SAPLINGS,
            Originals.of("", 0, "a", 0, "planks", 0, 6), new Generation(5, TAIGAS), new RubberTreeShape());
    public static final TreeType MAPLE = new TreeType("maple", "Maple", "Maple", "Maple", "Maple", 3, 2, LeafDrops.SAPLINGS,
            Originals.of("", 1, "a", 1, "planks", 1, 7), new Generation(5, biomes("forest")),
            new CrownedTreeShape(9, 11, 2, -4, Crowns::maple));
    public static final TreeType WILLOW = new TreeType("willow", "Willow", "Willow", "Willow", "Willow", 4, 2, LeafDrops.SAPLINGS_AND_STICKS,
            Originals.of("", 2, "a", 2, "planks", 2, 37), new Generation(4, SWAMPS),
            new CrownedTreeShape(5, 7, 3, -2, Crowns::willow));
    public static final TreeType BLUE_MAHOE = new TreeType("blue_mahoe", "Blue Mahoe", "Blue Mahoe", "Blue Mahoe", "BlueMahoe", 3, 4, LeafDrops.SAPLINGS_AND_STICKS,
            Originals.of("", 3, "a", 3, "planks", 3, 38), new Generation(3, JUNGLES),
            new CrownedTreeShape(4, 5, 2, -2, Crowns::blueMahoe));
    public static final TreeType HAZEL = new TreeType("hazel", "Hazel", "Hazel", "Hazel", "Hazel", 3, 2, new LeafDrops(1, true, "hazelnut"),
            Originals.of("", 4, "b", 0, "planks", 4, 39), new Generation(32, PLAINS),
            new CrownedTreeShape(4, 3, 3, 2, -1, Crowns::hazel));
    public static final TreeType CINNAMON = new TreeType("cinnamon", "Cinnamon", "Cinnamon", "Cinnamon", "Cinnamonwood", 3, 3, LeafDrops.SAPLINGS,
            Originals.of("", 5, "b", 1, "planks", 5, 97), new Generation(3, JUNGLES),
            new CrownedTreeShape(6, 8, 2, -4, Crowns::round));
    /** Needs a beach and nothing cold, wet or wooded near it. Sand is no soil for it, so not many beaches have one. */
    public static final TreeType COCONUT = new TreeType("coconut", "Coconut", "Coconut", "Coconut", "Coconutwood", 4, 1, new LeafDrops(2, false, "coconut"),
            Originals.of("", 6, "b", 2, "planks", 6, 98),
            new Generation(1, biomes("beach"), Stream.of(MOUNTAINS, FROZEN, TAIGAS, SWAMPS, WOODS).flatMap(List::stream).distinct().toList(), 0),
            new CrownedTreeShape(8, 12, 3, 0, Crowns::coconut));
    /** The only biome it likes is one of another mod. */
    public static final TreeType RAINBOWOOD = new TreeType("rainbowood", "Rainbowood", "Rainbow", "Rainbowood", "Rainbowood", 3, 3, LeafDrops.SAPLINGS,
            Originals.of("", 7, "b", 3, "planks", 7, 99), new Generation(4, List.of(), List.of(), 8192),
            new CrownedTreeShape(7, 9, 2, -4, Crowns::round));
    public static final TreeType BLUE_SPRUCE = new TreeType("blue_spruce", "Blue Spruce", "Blue Spruce", "Blue Spruce", "BlueSpruce", 6, 2, new LeafDrops(1 / 3.0, false, ""),
            Originals.of(".cd", 0, "c", 0, "planks2", 0, 239), new Generation(32, MOUNTAINS), new BlueSpruceShape());

    public static final List<TreeType> ALL = List.of(RUBBER, MAPLE, WILLOW, BLUE_MAHOE, HAZEL, CINNAMON, COCONUT, RAINBOWOOD, BLUE_SPRUCE);

    private TreeTypes() {}

    public static TreeType byName(String name) {
        return ALL.stream().filter(type -> type.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No such tree: " + name));
    }

    private static List<String> biomes(String... names) {
        return Stream.of(names).map(name -> "minecraft:" + name).toList();
    }
}
