package gregtech.block.tree;

import java.util.List;

/**
 * All trees that exist so far. To add another one, write its {@link TreeShape} and a line here, and run
 * {@code import_tree_textures.py}.
 */
public final class TreeTypes {
    private static final String PREFIX = "gregtech:gt.block.";

    /** Numbers from {@code BlockTreeLeavesAB}, {@code Loader_Worldgen} and {@code CS.BIOMES_RUBBER}. */
    public static final TreeType RUBBER = new TreeType("rubber", "Rubber", "Rubberwood", "WoodRubber", 2, 2,
            new TreeType.Originals(PREFIX + "leaves", PREFIX + "sapling", 0, PREFIX + "log.a", PREFIX + "beam.a", 0,
                    PREFIX + "planks", PREFIX + "planks.slab.0", 0),
            // Taiga, mega taiga and cold taiga with their hills. A grove counts as cold taiga for ores as well.
            new TreeType.Generation(5, List.of("minecraft:taiga", "minecraft:old_growth_pine_taiga",
                    "minecraft:old_growth_spruce_taiga", "minecraft:snowy_taiga", "minecraft:grove")),
            new RubberTreeShape());

    public static final List<TreeType> ALL = List.of(RUBBER);

    private TreeTypes() {}

    public static TreeType byName(String name) {
        return ALL.stream().filter(type -> type.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No such tree: " + name));
    }
}
