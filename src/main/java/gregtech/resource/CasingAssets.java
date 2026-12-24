package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTCasings;
import gregtech.registry.GTCreativeTabs;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the block states, models and English names of all machine casings and cast blocks. */
final class CasingAssets {
    private CasingAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTCasings.all().forEach((form, casings) -> {
            englishNames.addProperty(GTCreativeTabs.titleKey(form), form.category());
            casings.forEach((material, block) -> {
                ResourceLocation id = block.getId();
                ResourceLocation model = sharedModel(form, material);
                englishNames.addProperty(Util.makeDescriptionId("block", id), MaterialCatalog.get().englishName(form, material));
                GeneratedPack.addJson(files, id.withPrefix("blockstates/"), JsonParser.parseString("""
                        {"variants": {"": {"model": "%s"}}}""".formatted(model)).getAsJsonObject());
                GeneratedPack.addJson(files, id.withPrefix("models/item/"), MaterialAssets.placeholderModel());
                GeneratedPack.addJson(files, model.withPrefix("models/"), isPlain(form) ? plainModel(model) : layeredModel(model));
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

    private static JsonObject layeredModel(ResourceLocation texture) {
        return JsonParser.parseString("""
                {
                  "parent": "gregtech:block/tinted_cube",
                  "textures": {"tinted": "%1$s", "overlay": "%1$s_overlay"}
                }""".formatted(texture)).getAsJsonObject();
    }
}
