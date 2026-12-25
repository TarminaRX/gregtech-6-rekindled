package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.tree.TreeHole;
import gregtech.block.tree.TreeSaplingBlock;
import gregtech.block.tree.TreeType;
import gregtech.block.tree.TreeType.LeafDrops;
import gregtech.config.WorldgenSettings;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import gregtech.worldgen.TreesOnSurfaceFeature;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Creates the drops, tags and generation of trees. */
final class TreeData {
    /** For everything that is made of resin. */
    static final ResourceLocation RESIN = common("resins/rubber");

    /** Chances are for one in so many leaves. Each level of fortune makes that number smaller, see {@code BlockTreeLeavesAB.getDrops}. */
    private static final int[] ONE_IN = {50, 40, 30, 10, 5};
    /** Shears and silk touch give the leaves themselves. */
    private static final String KEEPS_LEAVES = """
            { "condition": "minecraft:any_of", "terms": [
                { "condition": "neoforge:can_item_perform_ability", "ability": "shears_dig" },
                { "condition": "minecraft:match_tool", "predicate": { "predicates": { "minecraft:enchantments": [
                    { "enchantments": "minecraft:silk_touch", "levels": { "min": 1 } }
                ] } } }
            ] }""";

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
        for (TreeHole kind : TreeHole.values()) {
            DeferredBlock<?> hole = GTTrees.holeOf(kind);
            data.addDrop(hole, "log/" + kind.tree().name());
            data.addBlockTag(BlockTags.LOGS.location(), hole.getId().toString());
            data.addBlockTag(BlockTags.MINEABLE_WITH_AXE.location(), hole.getId().toString());
        }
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
        addLeafDrops(tree);
    }

    private void addLeafDrops(TreeBlocks tree) {
        LeafDrops drops = tree.type().drops();
        StringBuilder children = new StringBuilder("""
                { "type": "minecraft:item", "name": "%s", "conditions": [%s] }, %s"""
                .formatted(tree.leaves().getId(), KEEPS_LEAVES, lucky(tree.sapling().getId(), drops.saplings(), "")));
        if (drops.hasStick()) {
            Material wood = MaterialCatalog.get().material(tree.type().material());
            children.append(", ").append(lucky(GregTech.id(ResourceNames.itemPath(MaterialCatalog.get().form("stick"), wood)), 2, ""));
        }
        String fruit = drops.fruit().isEmpty() ? "" : """
                , { "rolls": 1, "entries": [%s] }""".formatted(lucky(GregTech.id(drops.fruit()), 2,
                        "{ \"condition\": \"minecraft:inverted\", \"term\": " + KEEPS_LEAVES + " }, "));
        addJson(tree.leaves().getId().withPrefix("loot_table/blocks/"), """
                { "type": "minecraft:block", "pools": [{ "rolls": 1, "entries": [{ "type": "minecraft:alternatives", "children": [%s] }] }%s] }"""
                .formatted(children, fruit));
    }

    /** @param conditions more of them, with a comma behind, or empty */
    private static String lucky(ResourceLocation item, double howMany, String conditions) {
        String chances = Arrays.stream(ONE_IN).mapToObj(oneIn -> Float.toString((float) (howMany / oneIn))).collect(Collectors.joining(", "));
        return """
                { "type": "minecraft:item", "name": "%s", "conditions": [
                    %s{ "condition": "minecraft:survives_explosion" },
                    { "condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [%s] }
                ] }""".formatted(item, conditions, chances);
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

        String original = "tree." + type.name().replace("_", "");
        if (!WorldgenSettings.get().generates(original)) return;
        ResourceLocation generation = GregTech.id("trees_on_surface/" + type.name());
        JsonObject config = new JsonObject();
        config.addProperty("tree", tree.toString());
        addBiomes(config, "biomes", "has_tree/" + type.name(), type.generation().biomes());
        addBiomes(config, "avoided_biomes", "spoils_tree/" + type.name(), type.generation().avoided());
        config.addProperty("rarity", WorldgenSettings.get().rarity(original));
        config.addProperty("rarity_elsewhere", type.generation().rarityElsewhere());
        JsonObject feature = new JsonObject();
        feature.addProperty("type", GTTrees.TREES_ON_SURFACE.getId().toString());
        feature.add("config", config);
        GeneratedPack.addJson(files, generation.withPrefix("worldgen/configured_feature/"), feature);
        ResourceLocation where = type.generation().rarityElsewhere() > 0 ? BiomeTags.IS_OVERWORLD.location() : GregTech.id("has_tree/" + type.name());
        addOncePerChunk(files, generation, where, "add_trees_" + type.name());
    }

    /** As a tag, so that data packs can add some. */
    private void addBiomes(JsonObject config, String key, String tag, List<String> biomes) {
        if (biomes.isEmpty()) return;
        JsonArray names = new JsonArray();
        biomes.forEach(names::add);
        TagFiles.add(files, "tags/worldgen/biome/", GregTech.id(tag), names);
        config.addProperty(key, "#" + GregTech.id(tag));
    }

    /** Without any placement rules it runs once in every chunk. The original adds such things when vanilla is done, snow included. */
    static void addOncePerChunk(Map<ResourceLocation, String> files, ResourceLocation feature, ResourceLocation biomes, String modifier) {
        GeneratedPack.addJson(files, feature.withPrefix("worldgen/placed_feature/"), parse("""
                { "feature": "%s", "placement": [] }""".formatted(feature)));
        GeneratedPack.addJson(files, GregTech.id("neoforge/biome_modifier/" + modifier), parse("""
                { "type": "neoforge:add_features", "biomes": "#%s", "features": "%s", "step": "top_layer_modification" }"""
                .formatted(biomes, feature)));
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
        GeneratedPack.addJson(files, file, parse(json));
    }

    static JsonObject parse(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }
}
