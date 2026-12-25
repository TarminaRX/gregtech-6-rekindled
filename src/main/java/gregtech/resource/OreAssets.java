package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.block.HostTexture;
import gregtech.block.OreBlockType;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCreativeTabs;
import gregtech.registry.GTOreBlocks;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Creates the block states, models and English names of all ore blocks. */
final class OreAssets {
    private static final int FULL_LIGHT = 15;

    private OreAssets() {}

    /** Where the texture of an ore is, below {@code textures} and without the file ending. */
    static String texturePath(OreBlockType type, Material material) {
        return "block/material/" + ResourceNames.toSnakeCase(material.blockTextureSet())
                + "/" + ResourceNames.toSnakeCase(type.form().textureSet());
    }

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        // The text of a file is a single object, however many blocks have it.
        String placeholder = MaterialAssets.placeholderModel().toString();
        Map<ResourceLocation, String> blockStates = new HashMap<>();
        GTOreBlocks.all().forEach((type, blocks) -> {
            englishNames.addProperty(GTCreativeTabs.titleKey(type.form()), type.form().category());
            blocks.forEach((material, block) -> {
                ResourceLocation id = block.getId();
                ResourceLocation model = sharedModel(type, material);
                englishNames.addProperty(
                        Util.makeDescriptionId("block", id), MaterialCatalog.get().englishName(type.form(), material));
                files.put(id.withPath(path -> "blockstates/" + path + ".json"), blockStates.computeIfAbsent(model, shared -> {
                    GeneratedPack.addJson(files, shared.withPrefix("models/"), oreModel(type, material));
                    return blockState(shared).toString();
                }));
                files.put(id.withPath(path -> "models/item/" + path + ".json"), placeholder);
            });
        });
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    /** The model that all ores in the same ground with the same texture set share. Minecraft bakes it only once. */
    private static ResourceLocation sharedModel(OreBlockType type, Material material) {
        String textureSet = ResourceNames.toSnakeCase(material.blockTextureSet());
        return GregTech.id("block/" + type.path() + "/" + textureSet + (glows(material) ? "_glowing" : ""));
    }

    private static boolean glows(Material material) {
        return material.hasTag(MaterialTags.GLOWING);
    }

    private static JsonObject blockState(ResourceLocation modelName) {
        JsonObject model = new JsonObject();
        model.addProperty("model", modelName.toString());
        JsonObject variants = new JsonObject();
        variants.add("", model);
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        return state;
    }

    /** The ground, on top of it the ore in the colour of the material, and on top of that the uncoloured overlay. */
    private static JsonObject oreModel(OreBlockType type, Material material) {
        HostTexture host = type.texture();
        ResourceLocation ore = GregTech.id(texturePath(type, material));
        JsonObject textures = new JsonObject();
        textures.addProperty("top", host.top().toString());
        textures.addProperty("bottom", host.bottom().toString());
        textures.addProperty("side", host.side().toString());
        textures.addProperty("ore", ore.toString());
        textures.addProperty("overlay", ore.withSuffix("_overlay").toString());
        textures.addProperty("particle", "#ore");

        JsonObject tintedFace = face("#ore");
        tintedFace.addProperty("tintindex", 0);

        JsonArray layers = new JsonArray();
        layers.add(cube(face("#top"), face("#bottom"), face("#side")));
        layers.add(oreLayer(tintedFace, material));
        layers.add(oreLayer(face("#overlay"), material));

        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout_mipped");
        model.add("textures", textures);
        model.add("elements", layers);
        return model;
    }

    private static JsonObject oreLayer(JsonObject face, Material material) {
        JsonObject layer = cube(face, face, face);
        if (glows(material)) {
            JsonObject light = new JsonObject();
            light.addProperty("block_light", FULL_LIGHT);
            light.addProperty("ambient_occlusion", false);
            layer.add("neoforge_data", light);
        }
        return layer;
    }

    private static JsonObject cube(JsonObject top, JsonObject bottom, JsonObject side) {
        JsonObject faces = new JsonObject();
        for (Direction direction : Direction.values()) {
            JsonObject face = switch (direction) {
                case UP -> top.deepCopy();
                case DOWN -> bottom.deepCopy();
                default -> side.deepCopy();
            };
            face.addProperty("cullface", direction.getName());
            faces.add(direction.getName(), face);
        }
        JsonObject cube = new JsonObject();
        cube.add("from", corner(0));
        cube.add("to", corner(16));
        cube.add("faces", faces);
        return cube;
    }

    private static JsonObject face(String texture) {
        JsonObject face = new JsonObject();
        face.addProperty("texture", texture);
        return face;
    }

    private static JsonArray corner(int position) {
        JsonArray corner = new JsonArray();
        for (int axis = 0; axis < 3; axis++) corner.add(position);
        return corner;
    }
}
