package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.tree.TreeSaplingBlock;
import gregtech.block.tree.TreeType;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.worldgen.TreesOnSurfaceFeature;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;
import java.util.Map;

/** Creates the drops, tags and generation of trees. */
final class TreeData {
    /** For everything that is made of resin. */
    static final ResourceLocation RESIN = common("resins/rubber");

    /**
     * What {@code BlockTreeLeavesAB.getDrops} comes to: one in 50 leaves gives a sapling, one in 40 with the first level
     * of fortune, and one in 5 from the fourth on.
     */
    private static final String SAPLING_CHANCES = "0.02, 0.025, 0.033333335, 0.1, 0.2";

    private final Map<ResourceLocation, String> files;

    private TreeData(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        TreeData data = new TreeData(files);
        for (TreeBlocks tree : GTTrees.all()) {
            data.addDrops(tree);
            data.addTags(tree);
            data.addGeneration(tree.type());
            TreeCrafting.addTo(files, tree);
        }
        String hole = GTTrees.RUBBER_RESIN_HOLE.getId().toString();
        data.addDrop(GTTrees.RUBBER_RESIN_HOLE, "log/rubber");
        data.addBlockTag(BlockTags.LOGS.location(), hole);
        data.addBlockTag(BlockTags.MINEABLE_WITH_AXE.location(), hole);
        data.addDrop(GTTrees.SAP_BAG, GTTrees.SAP_BAG.getId().getPath());
        data.addItemTag(RESIN, GTTrees.RUBBER_RESIN.getId().toString());
        for (String ground : List.of("grass_block", "podzol", "dirt", "coarse_dirt")) {
            data.addBlockTag(TreesOnSurfaceFeature.GROUND.location(), "minecraft:" + ground);
        }
    }

    private void addDrops(TreeBlocks tree) {
        for (DeferredBlock<?> block : List.of(tree.sapling(), tree.log(), tree.beam(), tree.planks(), tree.slab())) {
            addDrop(block, block.getId().getPath());
        }
        addDrop(tree.bark(), tree.log().getId().getPath());
        addJson(tree.leaves().getId().withPrefix("loot_table/blocks/"), """
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "entries": [{ "type": "minecraft:alternatives", "children": [
                            {
                                "type": "minecraft:item", "name": "%s",
                                "conditions": [{ "condition": "minecraft:any_of", "terms": [
                                    { "condition": "neoforge:can_item_perform_ability", "ability": "shears_dig" },
                                    { "condition": "minecraft:match_tool", "predicate": { "predicates": { "minecraft:enchantments": [
                                        { "enchantments": "minecraft:silk_touch", "levels": { "min": 1 } }
                                    ] } } }
                                ] }]
                            },
                            {
                                "type": "minecraft:item", "name": "%s",
                                "conditions": [
                                    { "condition": "minecraft:survives_explosion" },
                                    { "condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [%s] }
                                ]
                            }
                        ] }]
                    }]
                }""".formatted(tree.leaves().getId(), tree.sapling().getId(), SAPLING_CHANCES));
    }

    private void addDrop(DeferredBlock<?> block, String item) {
        addJson(block.getId().withPrefix("loot_table/blocks/"), """
                {
                    "type": "minecraft:block",
                    "pools": [{
                        "rolls": 1,
                        "conditions": [{ "condition": "minecraft:survives_explosion" }],
                        "entries": [{ "type": "minecraft:item", "name": "%s" }]
                    }]
                }""".formatted(GregTech.id(item)));
    }

    /**
     * Logs are not in the group of those that burn, because the original does not allow charcoal from a furnace. Beams are
     * no logs there either.
     */
    private void addTags(TreeBlocks tree) {
        String name = "/" + tree.type().name();
        addTags(tree.sapling(), BlockTags.SAPLINGS, ItemTags.SAPLINGS, "saplings" + name);
        addTags(tree.leaves(), BlockTags.LEAVES, ItemTags.LEAVES, "leaves" + name);
        addTags(tree.log(), BlockTags.LOGS, ItemTags.LOGS, "logs" + name);
        addTags(tree.bark(), BlockTags.LOGS, ItemTags.LOGS, "logs" + name);
        addTags(tree.planks(), BlockTags.PLANKS, ItemTags.PLANKS, "planks" + name);
        addTags(tree.slab(), BlockTags.WOODEN_SLABS, ItemTags.WOODEN_SLABS, "slabs" + name);
        String beam = tree.beam().getId().toString();
        addBlockTag(common("beams" + name), beam);
        addItemTag(common("beams" + name), beam);
        for (DeferredBlock<?> wood : List.of(tree.log(), tree.bark(), tree.beam(), tree.planks(), tree.slab())) {
            addBlockTag(BlockTags.MINEABLE_WITH_AXE.location(), wood.getId().toString());
        }
    }

    private void addTags(DeferredBlock<?> block, TagKey<?> blocks, TagKey<?> items, String common) {
        String id = block.getId().toString();
        addBlockTag(blocks.location(), id);
        addItemTag(items.location(), id);
        addBlockTag(common(common), id);
        addItemTag(common(common), id);
    }

    private void addGeneration(TreeType type) {
        ResourceLocation tree = TreeSaplingBlock.featureOf(type).location();
        addJson(tree.withPrefix("worldgen/configured_feature/"), """
                { "type": "%s", "config": { "tree": "%s" } }""".formatted(GTTrees.TREE.getId(), type.name()));

        ResourceLocation generation = GregTech.id("trees_on_surface/" + type.name());
        ResourceLocation biomes = GregTech.id("has_tree/" + type.name());
        JsonArray names = new JsonArray();
        type.generation().biomes().forEach(names::add);
        TagFiles.add(files, "tags/worldgen/biome/", biomes, names);
        addJson(generation.withPrefix("worldgen/configured_feature/"), """
                { "type": "%s", "config": { "tree": "%s", "biomes": "#%s", "rarity": %d } }"""
                .formatted(GTTrees.TREES_ON_SURFACE.getId(), tree, biomes, type.generation().rarity()));
        // Without any placement rules it runs once in every chunk.
        addJson(generation.withPrefix("worldgen/placed_feature/"), """
                { "feature": "%s", "placement": [] }""".formatted(generation));
        // The original adds its trees when vanilla is done, snow included.
        addJson(GregTech.id("neoforge/biome_modifier/add_trees_" + type.name()), """
                { "type": "neoforge:add_features", "biomes": "#%s", "features": "%s", "step": "top_layer_modification" }"""
                .formatted(biomes, generation));
    }

    private void addBlockTag(ResourceLocation tag, String id) {
        TagFiles.add(files, "tags/block/", tag, listOf(id));
    }

    private void addItemTag(ResourceLocation tag, String id) {
        TagFiles.add(files, "tags/item/", tag, listOf(id));
    }

    private static JsonArray listOf(String id) {
        JsonArray list = new JsonArray();
        list.add(id);
        return list;
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }

    private void addJson(ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
