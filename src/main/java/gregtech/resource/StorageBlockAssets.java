package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.block.StorageBlock;
import gregtech.block.StorageBlockType;
import gregtech.item.StorageBlockItem;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCreativeTabs;
import gregtech.registry.GTStorageBlocks;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Creates the block states, models and English names of all storage blocks and crates.
 *
 * <p>Ten thousand blocks share some thirty models, because the original has only a few different pictures for them. In the
 * world, a crate does not show what is in it.
 */
public final class StorageBlockAssets {
    private static final String FOLDER = "block/storage/";
    private static final String USUAL_PICTURE = "metallic";
    /** Which texture sets have a picture of their own, by form. The script that imports the pictures checks this. */
    private static final Map<String, Map<String, Set<String>>> OTHER_PICTURES = Map.of(
            "blockRaw", Map.of(
                    "gem", Set.of("CUBE", "CUBE_SHINY", "DIAMOND", "EMERALD", "GEM_HORIZONTAL", "GEM_VERTICAL", "HEX", "LAPIS", "OPAL",
                            "REDSTONE", "RUBY", "SHARDS"),
                    "dull", Set.of("DULL"),
                    "shiny", Set.of("FIERY", "GLASS", "LIGNITE", "PRISMARINE", "QUARTZ", "SHINY")),
            "blockGem", Map.of(
                    "rough", Set.of("BRICK", "REDSTONE", "ROUGH", "STONE"),
                    "fine", Set.of("FINE", "FLINT", "LAPIS", "PAPER", "QUARTZ", "WOOD"),
                    "powder", Set.of("FOOD", "LIGNITE", "POWDER"),
                    "hex", Set.of("HEX")),
            "blockDust", Map.of("rough", Set.of("BRICK", "FLINT", "LAPIS", "LIGNITE", "QUARTZ", "REDSTONE", "ROUGH", "STONE")),
            "blockPlate", Map.of("wood", Set.of("LEAF", "WOOD")),
            "blockPlateGem", Map.of("wood", Set.of("LEAF", "WOOD")));
    private static final Set<String> WITH_OVERLAY = Set.of("block_raw/gem", "crate_gt_raw/metallic");
    private static final ResourceLocation CRATE = GregTech.id(FOLDER + "crate");
    private static final int FULL_LIGHT = 15;

    private StorageBlockAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        englishNames.addProperty(StorageBlockItem.WRONG_PLACE, "Cannot place Block in this Environment!");
        GTStorageBlocks.all().keySet().forEach(form -> englishNames.addProperty(GTCreativeTabs.titleKey(form), form.category()));

        // The text of a file is a single object, however many blocks have it.
        String placeholder = MaterialAssets.placeholderModel().toString();
        Map<ResourceLocation, String> blockStates = new HashMap<>();
        GTStorageBlocks.stream().forEach(holder -> {
            StorageBlock block = holder.get();
            ResourceLocation id = holder.getId();
            englishNames.addProperty(Util.makeDescriptionId("block", id), MaterialCatalog.get().englishName(block.type().form(), block.material()));
            files.put(id.withPath(path -> "blockstates/" + path + ".json"), blockStates.computeIfAbsent(blockModel(block), model -> {
                GeneratedPack.addJson(files, model.withPrefix("models/"), createBlockModel(block));
                return "{\"variants\":{\"\":{\"model\":\"" + model + "\"}}}";
            }));
            files.put(id.withPath(path -> "models/item/" + path + ".json"), placeholder);
        });
        StorageBlockType.ALL.stream().filter(StorageBlockType::isCrate).forEach(type ->
                GeneratedPack.addJson(files, crateItemModel(type).withPrefix("models/"), createCrateItemModel(type)));
        addEmptyCrate(files, englishNames, GTStorageBlocks.EMPTY_CRATE.getId(), "Crate");
        addEmptyCrate(files, englishNames, GTStorageBlocks.FIREPROOF_EMPTY_CRATE.getId(), "Crate (Fireproof)");
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    /** Looks like a full one. */
    private static void addEmptyCrate(Map<ResourceLocation, String> files, JsonObject englishNames, ResourceLocation id, String name) {
        englishNames.addProperty(Util.makeDescriptionId("block", id), name);
        files.put(id.withPath(path -> "blockstates/" + path + ".json"), "{\"variants\":{\"\":{\"model\":\"" + CRATE + "\"}}}");
        files.put(id.withPath(path -> "models/item/" + path + ".json"), "{\"parent\":\"" + CRATE + "\"}");
    }

    private static ResourceLocation blockModel(StorageBlock block) {
        return block.type().isCrate() ? CRATE : texture(block).withSuffix(glows(block) ? "_glowing" : "");
    }

    /** Only items show what is in a crate, on all sides. */
    public static ResourceLocation crateItemModel(StorageBlockType type) {
        return GregTech.id("block/storage/" + ResourceNames.toSnakeCase(type.form().textureSet()));
    }

    private static boolean glows(StorageBlock block) {
        return block.material().hasTag(MaterialTags.GLOWING);
    }

    private static ResourceLocation texture(StorageBlock block) {
        MaterialForm form = block.type().form();
        String picture = OTHER_PICTURES.getOrDefault(form.name(), Map.of()).entrySet().stream()
                .filter(entry -> entry.getValue().contains(block.material().blockTextureSet()))
                .map(Map.Entry::getKey).findFirst().orElse(USUAL_PICTURE);
        return texture(form, picture);
    }

    private static ResourceLocation texture(MaterialForm form, String picture) {
        return GregTech.id(FOLDER + ResourceNames.toSnakeCase(form.textureSet()) + "/" + picture);
    }

    private static JsonObject createBlockModel(StorageBlock block) {
        if (block.type().isCrate()) return JsonParser.parseString("""
                {"parent": "minecraft:block/cube_all", "textures": {"all": "%s"}}""".formatted(CRATE)).getAsJsonObject();
        return model(coloredLayers(texture(block)), glows(block));
    }

    private static JsonObject createCrateItemModel(StorageBlockType type) {
        List<Layer> contents = coloredLayers(texture(type.form(), USUAL_PICTURE));
        return model(Stream.concat(Stream.of(new Layer(CRATE, false)), contents.stream()).toList(), false);
    }

    private record Layer(ResourceLocation texture, boolean isTinted) {}

    /** What takes the colour of the material, and on top of that what keeps its own, if there is any. */
    private static List<Layer> coloredLayers(ResourceLocation texture) {
        Layer tinted = new Layer(texture, true);
        return WITH_OVERLAY.contains(texture.getPath().substring(FOLDER.length()))
                ? List.of(tinted, new Layer(texture.withSuffix("_overlay"), false)) : List.of(tinted);
    }

    private static JsonObject model(List<Layer> layers, boolean glows) {
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", layers.getFirst().texture.toString());
        JsonArray cubes = new JsonArray();
        for (Layer layer : layers) {
            String name = "layer" + cubes.size();
            textures.addProperty(name, layer.texture.toString());
            cubes.add(cube(name, layer.isTinted, glows));
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        if (layers.size() > 1) model.addProperty("render_type", "minecraft:cutout_mipped");
        model.add("textures", textures);
        model.add("elements", cubes);
        return model;
    }

    private static JsonObject cube(String texture, boolean isTinted, boolean glows) {
        JsonObject faces = new JsonObject();
        for (Direction side : Direction.values()) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", "#" + texture);
            face.addProperty("cullface", side.getName());
            if (isTinted) face.addProperty("tintindex", 0);
            faces.add(side.getName(), face);
        }
        JsonObject cube = JsonParser.parseString("{\"from\": [0, 0, 0], \"to\": [16, 16, 16]}").getAsJsonObject();
        cube.add("faces", faces);
        if (glows) {
            JsonObject light = new JsonObject();
            light.addProperty("block_light", FULL_LIGHT);
            light.addProperty("ambient_occlusion", false);
            cube.add("neoforge_data", light);
        }
        return cube;
    }
}
