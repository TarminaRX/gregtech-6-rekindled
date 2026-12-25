package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCasings;
import gregtech.registry.GTCreativeTabs;
import net.minecraft.Util;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the block states, models and English names of all machine casings and cast blocks. */
final class CasingAssets {
    private static final int FULL_LIGHT = 15;

    private CasingAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTCasings.all().forEach((form, casings) -> {
            englishNames.addProperty(GTCreativeTabs.titleKey(form), form.category());
            casings.forEach((material, block) -> {
                ResourceLocation id = block.getId();
                ResourceLocation texture = sharedModel(form, material);
                boolean glows = material.hasTag(MaterialTags.GLOWING);
                ResourceLocation model = glows ? texture.withSuffix("_glowing") : texture;
                englishNames.addProperty(Util.makeDescriptionId("block", id), MaterialCatalog.get().englishName(form, material));
                GeneratedPack.addJson(files, id.withPrefix("blockstates/"), JsonParser.parseString("""
                        {"variants": {"": {"model": "%s"}}}""".formatted(model)).getAsJsonObject());
                GeneratedPack.addJson(files, id.withPrefix("models/item/"), MaterialAssets.placeholderModel());
                GeneratedPack.addJson(files, model.withPrefix("models/"), glows ? glowingModel(texture, isPlain(form))
                        : isPlain(form) ? plainModel(texture) : layeredModel(texture));
            });
        });
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    /** The model of all casings with the same texture set, which is also the place of their texture. */
    private static ResourceLocation sharedModel(MaterialForm form, Material material) {
        return GregTech.id("block/material/" + ResourceNames.toSnakeCase(material.blockTextureSet())
                + "/" + ResourceNames.toSnakeCase(form.textureSet()));
    }

    /** The overlays of cast blocks are completely transparent, so they are left out. */
    private static boolean isPlain(MaterialForm form) {
        return form.name().equals("blockSolid");
    }

    private static JsonObject plainModel(ResourceLocation texture) {
        return JsonParser.parseString("""
                {
                  "parent": "minecraft:block/leaves",
                  "textures": {"all": "%s"}
                }""".formatted(texture)).getAsJsonObject();
    }

    /** Glowing materials look as bright in the dark as in daylight, as the original drew them. They light nothing around. */
    private static JsonObject glowingModel(ResourceLocation texture, boolean plain) {
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", texture.toString());
        textures.addProperty("tinted", texture.toString());
        JsonArray elements = new JsonArray();
        elements.add(glowingCube("tinted", true));
        if (!plain) {
            textures.addProperty("overlay", texture.withSuffix("_overlay").toString());
            elements.add(glowingCube("overlay", false));
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        if (!plain) model.addProperty("render_type", "minecraft:cutout_mipped");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject glowingCube(String texture, boolean tinted) {
        JsonObject faces = new JsonObject();
        for (Direction side : Direction.values()) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", "#" + texture);
            face.addProperty("cullface", side.getName());
            if (tinted) face.addProperty("tintindex", 0);
            faces.add(side.getName(), face);
        }
        JsonObject light = new JsonObject();
        light.addProperty("block_light", FULL_LIGHT);
        light.addProperty("sky_light", FULL_LIGHT);
        light.addProperty("ambient_occlusion", false);
        JsonObject cube = JsonParser.parseString("{\"from\": [0, 0, 0], \"to\": [16, 16, 16]}").getAsJsonObject();
        cube.add("faces", faces);
        cube.add("neoforge_data", light);
        return cube;
    }

    private static JsonObject layeredModel(ResourceLocation texture) {
        return JsonParser.parseString("""
                {
                  "parent": "gregtech:block/tinted_cube",
                  "textures": {"tinted": "%1$s", "overlay": "%1$s_overlay"}
                }""".formatted(texture)).getAsJsonObject();
    }
}
