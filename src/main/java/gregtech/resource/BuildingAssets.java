package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.building.BuildingKind;
import gregtech.block.building.FoamSprayItem.Mode;
import gregtech.block.building.RopeBlock;
import gregtech.block.building.ScaffoldBlock;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTBuildingBlocks.Track;
import gregtech.registry.GTBuildingBlocks.TrackKind;
import gregtech.registry.GTScaffolds;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Creates the block states, models and names of made building blocks, foam cans, scaffolds and ropes. All colours of a
 * kind share one grey model, and all scaffolds of a texture set share four, see {@code BuildingRendering}.
 */
final class BuildingAssets {
    /** Where the model of a bottom slab has to be turned to. The same for everything else that lies on a side. */
    private static final Map<String, String> TURNS = Map.of(
            "down", "", "up", ", \"x\": 180, \"uvlock\": true", "south", ", \"x\": 90, \"uvlock\": true",
            "west", ", \"x\": 90, \"y\": 90, \"uvlock\": true", "north", ", \"x\": 90, \"y\": 180, \"uvlock\": true",
            "east", ", \"x\": 90, \"y\": 270, \"uvlock\": true");
    private static final String CUBE = "{ \"from\": [0, 0, 0], \"to\": [16, 16, 16], \"faces\": {"
            + Arrays.stream(Direction.values()).map(side -> face(side.getName(), "all", side.getName(), true)).collect(Collectors.joining(",")) + "} }";
    private static final String SLAB = "{ \"from\": [0, 0, 0], \"to\": [16, 8, 16], \"faces\": {"
            + Arrays.stream(Direction.values()).map(side -> face(side.getName(), "all", side == Direction.UP ? "" : side.getName(), true))
            .collect(Collectors.joining(",")) + "} }";
    private static final String PANEL = "{ \"from\": [0, 0, 7], \"to\": [16, 16, 9], \"faces\": {"
            + Arrays.stream(Direction.values()).map(side -> face(side.getName(), "all", "", true)).collect(Collectors.joining(",")) + "} }";

    private static final List<ModelBox> BRIDGE_RODS = List.of(
            new ModelBox(2, 12, 0, 4, 14, 16, ModelBox.ALL), new ModelBox(6, 10, 0, 10, 14, 16, ModelBox.ALL), new ModelBox(12, 12, 0, 14, 14, 16, ModelBox.ALL));
    private static final ModelBox BRIDGE_PLATE = new ModelBox(0, 14, 0, 16, 16, 16, ModelBox.ALL);
    private static final ModelBox HATCH = new ModelBox(0, 10, 0, 16, 16, 16, ModelBox.ALL);
    /** Seen from the south, as the front of a scaffold. */
    private static final ModelBox LOWER_RUNG = new ModelBox(2, 4, 0, 14, 5, 4, ModelBox.ALL);
    private static final ModelBox UPPER_RUNG = new ModelBox(2, 12, 0, 14, 13, 4, ModelBox.ALL);
    private static final int BELOW_HATCH = 10;
    private static final int BLOCK = 16;
    private static final int DESIGNS = 4;
    private static final int QUARTER = 90;

    private final Map<ResourceLocation, String> files;
    private final JsonObject names = new JsonObject();

    private BuildingAssets(Map<ResourceLocation, String> files) {
        this.files = files;
    }

    static void addTo(Map<ResourceLocation, String> files) {
        BuildingAssets assets = new BuildingAssets(files);
        assets.addColored();
        assets.addOwnedFoam();
        assets.addPanels();
        assets.addPath();
        assets.addRails();
        assets.addCans();
        GTScaffolds.scaffolds().forEach(assets::addScaffold);
        assets.addRopes();
        assets.addTexts();
        GeneratedPack.addEnglishNames(files, assets.names);
    }

    // Colours

    private void addColored() {
        for (BuildingKind kind : BuildingKind.values()) {
            ResourceLocation model = modelOf(kind);
            // Glowing glass has the same picture. What makes it glow is the light in the block itself.
            ResourceLocation texture = kind == BuildingKind.GLOWING_GLASS ? modelOf(BuildingKind.GLASS) : model;
            addModel(model, renderType(kind), texture, CUBE);
            addModel(model.withSuffix("_slab"), renderType(kind), texture, SLAB);
            for (DyeColor color : DyeColor.values()) {
                String name = nameOf(color) + " " + kind.englishName();
                addSimple(GTBuildingBlocks.block(kind, color).getId(), model, name);

                ResourceLocation slab = GTBuildingBlocks.slab(kind, color).getId();
                addJson(slab.withPrefix("blockstates/"), "{ \"variants\": {" + TURNS.entrySet().stream()
                        .map(turn -> "\"facing=" + turn.getKey() + "\": { \"model\": \"" + model + "_slab\"" + turn.getValue() + " }")
                        .collect(Collectors.joining(",")) + "} }");
                addItemLike(slab, model.withSuffix("_slab"));
                addName("block", slab, name + " Slab");
            }
        }
    }

    private static ResourceLocation modelOf(BuildingKind kind) {
        return GregTech.id("block/building/" + kind.path());
    }

    private static String renderType(BuildingKind kind) {
        return kind.isGlass() ? "minecraft:translucent" : kind == BuildingKind.FRESH_FOAM ? "minecraft:cutout_mipped" : "minecraft:solid";
    }

    private void addOwnedFoam() {
        ResourceLocation id = GTBuildingBlocks.OWNED_FOAM.getId();
        ResourceLocation dry = GregTech.id("block/building/owned_construction_foam");
        ResourceLocation fresh = GregTech.id("block/building/fresh_owned_construction_foam");
        addModel(dry, "minecraft:solid", dry, CUBE);
        addModel(fresh, "minecraft:cutout_mipped", fresh, CUBE);
        addJson(id.withPrefix("blockstates/"), """
                { "variants": {
                    "dry=false,owned=false": { "model": "%s" }, "dry=true,owned=false": { "model": "%s" },
                    "dry=false,owned=true": { "model": "%s" }, "dry=true,owned=true": { "model": "%s" }
                } }""".formatted(modelOf(BuildingKind.FRESH_FOAM), modelOf(BuildingKind.FOAM), fresh, dry));
        addItemLike(id, dry);
        addName("block", id, "C-Foam Block");
    }

    /** Two pixels thick, in the middle of the slot like in the original. */
    private void addPanels() {
        GTBuildingBlocks.panels().values().forEach(panel -> {
            ResourceLocation model = modelOf(panel.get().kind()).withSuffix("_panel");
            addModel(model, "minecraft:solid", modelOf(panel.get().kind()), PANEL);
            addItemLike(panel.getId(), model);
            // They are called the same in all colours.
            addName("item", panel.getId(), panel.get().kind().englishName() + " Panel");
        });
    }

    static String nameOf(DyeColor color) {
        return Arrays.stream(color.getName().split("_")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(Collectors.joining(" "));
    }

    // Ways

    private void addPath() {
        ResourceLocation id = GTBuildingBlocks.PATH.getId();
        ResourceLocation model = id.withPrefix("block/");
        addPathModel(model, 15, "path/side");
        addPathModel(model.withSuffix("_half"), 7, "path/half_side");
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { "half=false": { "model": "%1$s" }, "half=true": { "model": "%1$s_half" } } }""".formatted(model));
        addItemLike(id, model);
        addName("block", id, "Path");
    }

    private void addPathModel(ResourceLocation model, int height, String side) {
        String sides = Direction.Plane.HORIZONTAL.stream().map(direction -> face(direction.getName(), "%s", direction.getName(), false)).collect(Collectors.joining(","));
        addJson(model.withPrefix("models/"), """
                {
                    "parent": "minecraft:block/block", "render_type": "minecraft:cutout_mipped",
                    "textures": { "particle": "minecraft:block/dirt", "dirt": "minecraft:block/dirt", "top": "gregtech:block/path/top", "side": "gregtech:block/%1$s" },
                    "elements": [
                        { "from": [0, 0, 0], "to": [16, %2$d, 16], "faces": { %3$s, "down": { "texture": "#dirt", "cullface": "down" }, "up": { "texture": "#top" } } },
                        { "from": [0, 0, 0], "to": [16, %2$d, 16], "faces": { %4$s } }
                    ]
                }""".formatted(side, height, sides.replace("%s", "dirt"), sides.replace("%s", "side")));
    }

    private void addRails() {
        for (Track track : GTBuildingBlocks.tracks()) {
            ResourceLocation id = track.block().getId();
            String material = "/" + track.material().name();
            if (track.kind() == TrackKind.PLAIN) {
                addPlainTrack(id, GregTech.id("block/track/straight" + material), GregTech.id("block/track/turned" + material));
            } else {
                ResourceLocation texture = GregTech.id("block/track/" + track.kind().name().toLowerCase(Locale.ROOT) + material);
                addStraightRail(id, "powered", texture, texture.withPath(path -> path.replace(material, "_powered" + material)));
            }
            addName("block", id, track.material().englishName() + " " + track.kind().englishName());
        }
        ResourceLocation stripe = GTBuildingBlocks.ROAD_STRIPE.getId();
        addStraightRail(stripe, "reflector", GregTech.id("block/track/road_stripe"), GregTech.id("block/track/road_reflector"));
        addName("block", stripe, "Road Stripe");
    }

    private void addPlainTrack(ResourceLocation id, ResourceLocation straight, ResourceLocation turned) {
        addRailModels(id, "", straight);
        ResourceLocation model = id.withPrefix("block/");
        addJson(id.withPrefix("models/block/").withSuffix("_corner"), railModel("rail_curved", turned));
        addJson(id.withPrefix("blockstates/"), """
                { "variants": { %2$s,
                    "shape=south_east": { "model": "%1$s_corner" }, "shape=south_west": { "model": "%1$s_corner", "y": 90 },
                    "shape=north_west": { "model": "%1$s_corner", "y": 180 }, "shape=north_east": { "model": "%1$s_corner", "y": 270 }
                } }""".formatted(model, straightShapes(model, "")));
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(straight));
    }

    /** One that has two looks but no corners. */
    private void addStraightRail(ResourceLocation id, String property, ResourceLocation off, ResourceLocation on) {
        addRailModels(id, "", off);
        addRailModels(id, "_on", on);
        ResourceLocation model = id.withPrefix("block/");
        addJson(id.withPrefix("blockstates/"), "{ \"variants\": {" + straightShapes(model, "," + property + "=false") + ","
                + straightShapes(model.withSuffix("_on"), "," + property + "=true") + "} }");
        GeneratedPack.addJson(files, id.withPrefix("models/item/"), GeneratedPack.flatItemModel(off));
    }

    private void addRailModels(ResourceLocation id, String suffix, ResourceLocation texture) {
        ResourceLocation model = id.withPrefix("models/block/").withSuffix(suffix);
        addJson(model, railModel("rail_flat", texture));
        addJson(model.withSuffix("_raised_ne"), railModel("template_rail_raised_ne", texture));
        addJson(model.withSuffix("_raised_sw"), railModel("template_rail_raised_sw", texture));
    }

    private static String railModel(String parent, ResourceLocation texture) {
        return """
                { "parent": "minecraft:block/%s", "render_type": "minecraft:cutout", "textures": { "rail": "%s" } }""".formatted(parent, texture);
    }

    /** @param condition what else has to be true, with a comma in front, or empty */
    private static String straightShapes(ResourceLocation model, String condition) {
        return """
                "shape=north_south%2$s": { "model": "%1$s" }, "shape=east_west%2$s": { "model": "%1$s", "y": 90 },
                "shape=ascending_east%2$s": { "model": "%1$s_raised_ne", "y": 90 }, "shape=ascending_west%2$s": { "model": "%1$s_raised_sw", "y": 90 },
                "shape=ascending_north%2$s": { "model": "%1$s_raised_ne" }, "shape=ascending_south%2$s": { "model": "%1$s_raised_sw" }"""
                .formatted(model, condition);
    }

    // Cans

    private void addCans() {
        GTBuildingBlocks.cans().values().forEach(can -> {
            ResourceLocation id = can.getId();
            ResourceLocation texture = id.withPrefix("item/");
            JsonObject model = GeneratedPack.flatItemModel(texture);
            if (can != GTBuildingBlocks.EMPTY_CAN) {
                ResourceLocation used = texture.withSuffix("_used");
                GeneratedPack.addJson(files, used.withPrefix("models/"), GeneratedPack.flatItemModel(used));
                model.add("overrides", TreeData.parse("""
                        { "overrides": [{ "predicate": { "gregtech:used": 1 }, "model": "%s" }] }""".formatted(used)).getAsJsonArray("overrides"));
            }
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), model);
        });
        addCanNames(GTBuildingBlocks.EMPTY_CAN.getId(), "Empty Spray Can", "Used for making Sprays");
        addCanNames(GregTech.id("spray_can/foam_remover"), "C-Foam Removal Spray", "Can remove C-Foam");
        addCanNames(GregTech.id("spray_can/foam_hardener"), "Hardening Spray", "Can harden C-Foam");
        for (DyeColor color : DyeColor.values()) {
            String use = "Can place " + nameOf(color) + " C-Foam";
            addCanNames(GregTech.id("spray_can/construction_foam/" + color.getName()), "C-Foam Spray (" + nameOf(color) + ")", use);
            addCanNames(GregTech.id("spray_can/owned_construction_foam/" + color.getName()), "Advanced C-Foam Spray (" + nameOf(color) + ")", use);
        }
    }

    private void addCanNames(ResourceLocation id, String name, String tooltip) {
        addName("item", id, name);
        names.addProperty(Util.makeDescriptionId("item", id) + ".tooltip", tooltip);
    }

    // Climbing

    private void addScaffold(DeferredBlock<ScaffoldBlock> scaffold) {
        Material material = materialOf(scaffold.get());
        boolean glows = material.hasTag(MaterialTags.GLOWING);
        ResourceLocation model = GregTech.id("block/scaffold/" + ResourceNames.toSnakeCase(material.blockTextureSet()) + (glows ? "_glowing" : ""));
        if (!files.containsKey(model.withPrefix("models/").withSuffix("_0.json"))) addScaffoldModels(model, GregTech.id(AnvilAssets.texturePath(material)), glows);

        JsonObject variants = new JsonObject();
        for (int design = 0; design < DESIGNS; design++) {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                variants.add(ScaffoldBlock.DESIGN.getName() + "=" + design + ",facing=" + front.getName(), TreeData.parse("""
                        { "model": "%s_%d", "y": %d, "uvlock": true }""".formatted(model, design, front.get2DDataValue() * QUARTER)));
            }
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        ResourceLocation id = scaffold.getId();
        GeneratedPack.addJson(files, id.withPrefix("blockstates/"), state);
        addItemLike(id, model.withSuffix("_" + ScaffoldBlock.TOP));
        addName("block", id, scaffold.get().definition().displayName());
    }

    /** Those of a group look like the first one of it. */
    static Material materialOf(ScaffoldBlock scaffold) {
        return MaterialCatalog.get().material(scaffold.definition().parameters().getString("gt.material").replace("AnyTungsten", "Tungsten"));
    }

    private void addScaffoldModels(ResourceLocation model, ResourceLocation rods, boolean glows) {
        for (int design = 0; design < DESIGNS; design++) {
            JsonArray boxes = new JsonArray();
            switch (design) {
                case ScaffoldBlock.BRIDGE -> {
                    boxes.add(BRIDGE_PLATE.element(side -> "#plate", true, glows));
                    BRIDGE_RODS.forEach(rod -> boxes.add(rod.element(side -> "#rod", true, glows)));
                }
                case ScaffoldBlock.CLOSED -> boxes.add(new ModelBox(0, 0, 0, BLOCK, BLOCK, BLOCK, ModelBox.ALL).element(side -> "#plate", true, glows));
                default -> {
                    boolean hasHatch = design == ScaffoldBlock.TOP;
                    int height = hasHatch ? BELOW_HATCH : BLOCK;
                    for (int x : new int[] {0, BLOCK - 2}) {
                        for (int z : new int[] {0, BLOCK - 2}) {
                            boxes.add(new ModelBox(x, 0, z, x + 2, height, z + 2, ModelBox.ALL).element(side -> "#rod", true, glows));
                        }
                    }
                    boxes.add(LOWER_RUNG.element(side -> "#plate", true, glows));
                    if (!hasHatch) boxes.add(UPPER_RUNG.element(side -> "#plate", true, glows));
                    if (!hasHatch) break;
                    boxes.add(HATCH.element(side -> "#plate", true, glows));
                    boxes.add(new ModelBox(0, BELOW_HATCH, 0, BLOCK, BLOCK, BLOCK, Set.of(Direction.UP, Direction.DOWN))
                            .element(side -> "#hatch", true, glows));
                }
            }
            JsonObject content = TreeData.parse("""
                    {
                        "parent": "minecraft:block/block", "render_type": "minecraft:cutout_mipped",
                        "textures": { "particle": "#plate", "plate": "gregtech:block/scaffold/plate", "hatch": "gregtech:block/scaffold/hatch", "rod": "%s" }
                    }""".formatted(rods));
            content.add("elements", boxes);
            GeneratedPack.addJson(files, model.withPrefix("models/").withSuffix("_" + design), content);
        }
    }

    private void addRopes() {
        ResourceLocation wall = GregTech.id("block/rope/wall");
        ResourceLocation ceiling = GregTech.id("block/rope/ceiling");
        ResourceLocation floor = GregTech.id("block/rope/floor");
        addRopeModel(wall, new ModelBox(6, 0, 12, 10, 16, 16, ModelBox.ALL));
        addRopeModel(ceiling, new ModelBox(6, 0, 6, 10, 16, 10, ModelBox.ALL));
        addRopeModel(floor, new ModelBox(2, 0, 2, 14, 4, 14, ModelBox.ALL), new ModelBox(4, 4, 4, 12, 8, 12, ModelBox.ALL));
        GTScaffolds.ropes().values().forEach(rope -> {
            ResourceLocation id = rope.getId();
            String side = RopeBlock.FACING.getName() + "=";
            addJson(id.withPrefix("blockstates/"), """
                    { "variants": {
                        "%1$sdown": { "model": "%4$s" }, "%1$sup": { "model": "%3$s" },
                        "%1$ssouth": { "model": "%2$s" }, "%1$swest": { "model": "%2$s", "y": 90 },
                        "%1$snorth": { "model": "%2$s", "y": 180 }, "%1$seast": { "model": "%2$s", "y": 270 }
                    } }""".formatted(side, wall, ceiling, floor));
            addItemLike(id, floor);
            addName("block", id, rope.get().definition().displayName());
        });
    }

    private void addRopeModel(ResourceLocation model, ModelBox... boxes) {
        JsonArray elements = new JsonArray();
        for (ModelBox box : boxes) elements.add(box.element(side -> "#all", true, false));
        JsonObject content = TreeData.parse("""
                { "parent": "minecraft:block/block", "textures": { "particle": "#all", "all": "gregtech:block/rope/colored" } }""");
        content.add("elements", elements);
        GeneratedPack.addJson(files, model.withPrefix("models/"), content);
    }

    // Texts

    private void addTexts() {
        Map<Mode, String> modes = Map.of(Mode.BLOCK, "Single Block Mode", Mode.LINE, "4m Line Mode", Mode.AREA, "3mx3m Area Mode",
                Mode.SLAB, "Single Slab Mode", Mode.SLAB_AREA, "3mx3m Slab Mode");
        modes.forEach((mode, name) -> names.addProperty(mode.translationKey(), name));
        names.addProperty("itemGroup.gregtech.building_blocks", "Building Blocks");
        names.addProperty("tooltip.gregtech.walk_speed", "This Block alters the Walk Speed");
        names.addProperty("tooltip.gregtech.spawn_proof", "Mobs cannot Spawn on this Block");
        names.addProperty("tooltip.gregtech.rail_speed", "Rail Speed: %sx");
        names.addProperty("tooltip.gregtech.spray_can.full", "Full");
        names.addProperty("tooltip.gregtech.spray_can.used", "Used");
        names.addProperty("tooltip.gregtech.spray_can.owned", " (C-Foam only breakable by Owner once dry)");
        names.addProperty("tooltip.gregtech.spray_can.left", "Remaining Uses: %s");
        names.addProperty("tooltip.gregtech.spray_can.unstackable", "Not usable when stacked!");
    }

    // Files

    private static String face(String side, String texture, String culledBy, boolean isTinted) {
        return "\"" + side + "\": { \"texture\": \"#" + texture + "\"" + (culledBy.isEmpty() ? "" : ", \"cullface\": \"" + culledBy + "\"")
                + (isTinted ? ", \"tintindex\": 0" : "") + " }";
    }

    private void addModel(ResourceLocation model, String renderType, ResourceLocation texture, String element) {
        addJson(model.withPrefix("models/"), """
                { "parent": "minecraft:block/block", "render_type": "%s", "textures": { "particle": "#all", "all": "%s" }, "elements": [%s] }"""
                .formatted(renderType, texture, element));
    }

    private void addSimple(ResourceLocation id, ResourceLocation model, String name) {
        addJson(id.withPrefix("blockstates/"), "{ \"variants\": { \"\": { \"model\": \"" + model + "\" } } }");
        addItemLike(id, model);
        addName("block", id, name);
    }

    private void addItemLike(ResourceLocation id, ResourceLocation model) {
        addJson(id.withPrefix("models/item/"), "{ \"parent\": \"" + model + "\" }");
    }

    private void addName(String type, ResourceLocation id, String name) {
        names.addProperty(Util.makeDescriptionId(type, id), name);
    }

    private void addJson(ResourceLocation file, String content) {
        GeneratedPack.addJson(files, file, TreeData.parse(content));
    }
}
