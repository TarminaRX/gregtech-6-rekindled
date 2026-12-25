package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.tree.SeasonalLeaves;
import gregtech.block.tree.TreeHole;
import gregtech.block.tree.TreeTypes;
import gregtech.registry.GTTrees;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.time.LocalDate;
import java.util.Map;

/** Creates the block states, models and English names of trees, their wood and what seeps out of them. {@link WoodAssets} uses it as well. */
final class TreeAssets {
    private final Map<ResourceLocation, String> files;
    private final JsonObject englishNames = new JsonObject();

    TreeAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        TreeAssets assets = new TreeAssets(files);
        assets.englishNames.addProperty(GTTrees.TAB_TITLE, "Trees");
        GTTrees.all().forEach(assets::addTree);
        for (TreeHole kind : TreeHole.values()) assets.addHole(kind);
        ResourceLocation resin = GTTrees.RUBBER_RESIN.getId();
        assets.englishNames.addProperty(Util.makeDescriptionId("item", resin), "Rubber Resin");
        GeneratedPack.addJson(files, resin.withPrefix("models/item/"), GeneratedPack.flatItemModel(resin.withPrefix("item/")));
        assets.addSapBag();
        assets.finish();
    }

    /** Writes down all names. */
    void finish() {
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private void addTree(TreeBlocks tree) {
        String name = tree.type().englishName();
        addSapling(tree.sapling().getId(), name + " Sapling");
        addCube(tree.leaves().getId(), tree.type().leavesName() + " Leaves", """
                { "parent": "minecraft:block/%s", "render_type": "minecraft:cutout_mipped", "textures": { "all": "%s" } }"""
                // Those of rainbowood are tinted.
                .formatted(tree.type() == TreeTypes.RAINBOWOOD ? "leaves" : "cube_all",
                        texture("leaves", tree) + SeasonalLeaves.suffix(tree.type(), LocalDate.now()).orElse("")));
        addLogs(tree.log().getId(), tree.bark().getId(), tree.type().name(), name + " Log");
        addBeam(tree.beam().getId(), texture("beam", tree), texture("beam_top", tree), name + " Beam");
        addPlanks(tree.planks().getId(), texture("planks", tree), tree.type().plankName() + " Planks");
        addSlab(tree.slab().getId(), texture("planks", tree), tree.type().plankName() + " Slab");
    }

    /** Both logs have the same name in the original. */
    void addLogs(ResourceLocation log, ResourceLocation bark, String tree, String name) {
        addPillar(log, texture("log", tree), texture("log_top", tree), "", "");
        addName(log, name);
        addCube(bark, name, cube(texture("log", tree)));
    }

    void addPlanks(ResourceLocation id, String texture, String name) {
        addCube(id, name, cube(texture));
    }

    private void addSapling(ResourceLocation id, String name) {
        addName(id, name);
        ResourceLocation model = id.withPrefix("block/");
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(model));
        addJson(id.withPrefix("models/block/"), """
                { "parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": { "cross": "%s" } }""".formatted(model));
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(model));
    }

    private void addCube(ResourceLocation id, String name, String model) {
        addName(id, name);
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { "": { "model": "%s" } } }""".formatted(id.withPrefix("block/")));
        addJson(id.withPrefix("models/block/"), model);
        addItem(id);
    }

    /**
     * @param condition     what else has to be true for the three directions, with a comma in front, or empty
     * @param otherVariants more variants of the block state, with a comma in front, or empty
     */
    private void addPillar(ResourceLocation id, String side, String end, String condition, String otherVariants) {
        ResourceLocation model = id.withPrefix("block/");
        addJson(id.withPrefix("blockstates/"), """
                { "variants": {
                    "axis=x%2$s": { "model": "%1$s_horizontal", "x": 90, "y": 90 },
                    "axis=y%2$s": { "model": "%1$s" },
                    "axis=z%2$s": { "model": "%1$s_horizontal", "x": 90 }%3$s
                } }""".formatted(model, condition, otherVariants));
        for (String suffix : new String[] {"", "_horizontal"}) {
            addJson(id.withPrefix("models/block/").withSuffix(suffix), """
                    { "parent": "minecraft:block/cube_column%s", "textures": { "side": "%s", "end": "%s" } }""".formatted(suffix, side, end));
        }
        addItem(id);
    }

    void addBeam(ResourceLocation id, String side, String end, String name) {
        ResourceLocation seamless = id.withPrefix("block/").withSuffix("_seamless");
        addPillar(id, side, end, ",seamless=false", """
                , "seamless=true": { "model": "%s" }""".formatted(seamless));
        addJson(id.withPrefix("models/block/").withSuffix("_seamless"), cube(side));
        addName(id, name);
    }

    /** The model lies on the ground. The planks do not turn with it, which is what the lock is for. */
    void addSlab(ResourceLocation id, String texture, String name) {
        addJson(id.withPrefix("blockstates/"), """
                { "variants": {
                    "facing=down": { "model": "%1$s" },
                    "facing=up": { "model": "%1$s", "x": 180, "uvlock": true },
                    "facing=south": { "model": "%1$s", "x": 90, "uvlock": true },
                    "facing=west": { "model": "%1$s", "x": 90, "y": 90, "uvlock": true },
                    "facing=north": { "model": "%1$s", "x": 90, "y": 180, "uvlock": true },
                    "facing=east": { "model": "%1$s", "x": 90, "y": 270, "uvlock": true }
                } }""".formatted(id.withPrefix("block/")));
        addJson(id.withPrefix("models/block/"), """
                { "parent": "minecraft:block/slab", "textures": { "bottom": "%1$s", "top": "%1$s", "side": "%1$s" } }""".formatted(texture));
        addItem(id);
        addName(id, name);
    }

    private void addHole(TreeHole kind) {
        ResourceLocation hole = GTTrees.holeOf(kind).getId();
        addName(hole, kind == TreeHole.RUBBER ? "Rubber Resin Hole" : "Tapped " + kind.tree().englishName());
        JsonObject variants = new JsonObject();
        for (boolean hasResin : new boolean[] {false, true}) {
            String suffix = !hasResin ? "" : kind == TreeHole.RUBBER ? "_with_resin" : "_with_sap";
            int turn = 0;
            for (String side : new String[] {"north", "east", "south", "west"}) {
                variants.add("facing=" + side + ",has_resin=" + hasResin, JsonParser.parseString("""
                        { "model": "%s", "y": %d }""".formatted(hole.withPrefix("block/").withSuffix(suffix), turn)));
                turn += 90;
            }
            // Bark covers its ends as well.
            addJson(hole.withPrefix("models/block/").withSuffix(suffix), """
                    { "parent": "minecraft:block/orientable", "textures": { "front": "%1$s", "side": "%2$s", "top": "%2$s" } }"""
                    .formatted(hole.withPrefix("block/").withSuffix(suffix), texture("log", kind.tree().name())));
        }
        JsonObject states = new JsonObject();
        states.add("variants", variants);
        GeneratedPack.addJson(files, hole.withPrefix("blockstates/"), states);
    }

    /** Two boxes in the same place: leather, which is tinted, and what is drawn on top of it. */
    private void addSapBag() {
        ResourceLocation bag = GTTrees.SAP_BAG.getId();
        addName(bag, "Resin/Sap Bag");
        JsonObject variants = new JsonObject();
        for (boolean isFull : new boolean[] {false, true}) {
            String model = isFull ? "_full" : "";
            int turn = 0;
            for (String side : new String[] {"north", "east", "south", "west"}) {
                variants.add("facing=" + side + ",full=" + isFull, JsonParser.parseString("""
                        { "model": "%s", "y": %d }""".formatted(bag.withPrefix("block/").withSuffix(model), turn)));
                turn += 90;
            }
            addJson(bag.withPrefix("models/block/").withSuffix(model), """
                    {
                        "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                        "textures": { "particle": "%1$s/side", "side": "%1$s/side", "top": "%1$s/top", "bottom": "%1$s/bottom",
                            "side_overlay": "%2$s/side", "top_overlay": "%2$s/top", "bottom_overlay": "%2$s/bottom" },
                        "elements": [%3$s, %4$s]
                    }""".formatted(GregTech.id("block/sap_bag/colored"), GregTech.id("block/sap_bag/overlay" + model),
                    bagLayer("", ", \"tintindex\": 0"), bagLayer("_overlay", "")));
        }
        JsonObject states = new JsonObject();
        states.add("variants", variants);
        GeneratedPack.addJson(files, bag.withPrefix("blockstates/"), states);
        addItem(bag);
    }

    private static String bagLayer(String suffix, String tint) {
        return """
                { "from": [5, 0, 0], "to": [11, 7, 6], "faces": {
                    "north": { "texture": "#side%1$s", "cullface": "north"%2$s }, "south": { "texture": "#side%1$s"%2$s },
                    "west": { "texture": "#side%1$s"%2$s }, "east": { "texture": "#side%1$s"%2$s },
                    "up": { "texture": "#top%1$s"%2$s }, "down": { "texture": "#bottom%1$s", "cullface": "down"%2$s }
                } }""".formatted(suffix, tint);
    }

    private static String texture(String part, TreeBlocks tree) {
        return texture(part, tree.type().name());
    }

    static String texture(String part, String wood) {
        return GregTech.id("block/" + part + "/" + wood).toString();
    }

    private static String cube(String texture) {
        return """
                { "parent": "minecraft:block/cube_all", "textures": { "all": "%s" } }""".formatted(texture);
    }

    private void addItem(ResourceLocation id) {
        addJson(id.withPrefix("models/item/"), """
                { "parent": "%s" }""".formatted(id.withPrefix("block/")));
    }

    private void addName(ResourceLocation block, String name) {
        englishNames.addProperty(Util.makeDescriptionId("block", block), name);
    }

    private void addJson(ResourceLocation file, String json) {
        GeneratedPack.addJson(files, file, JsonParser.parseString(json).getAsJsonObject());
    }
}
