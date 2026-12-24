package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.pipe.FluidPipeType;
import gregtech.registry.GTPipes;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * Creates the models and English names of pipes.
 *
 * <p>There is one model for each size in each texture set. It draws itself with the arms that a pipe has at the moment,
 * so the 64 ways to connect one need no files.
 */
final class PipeAssets {
    private PipeAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTPipes.fluidPipes().forEach(pipe -> {
            ResourceLocation id = pipe.getId();
            FluidPipeType type = pipe.get().type();
            ResourceLocation model = modelOf(type);
            englishNames.addProperty(Util.makeDescriptionId("block", id), type.definition().displayName());
            GeneratedPack.addJson(files, model.withPrefix("models/"), model(type));
            GeneratedPack.addJson(files, id.withPrefix("blockstates/"), JsonParser.parseString("""
                    {"variants": {"": {"model": "%s"}}}""".formatted(model)).getAsJsonObject());
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), JsonParser.parseString("""
                    {"parent": "%s"}""".formatted(model)).getAsJsonObject());
        });
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private static ResourceLocation modelOf(FluidPipeType type) {
        String texture = texture(type, type.size().form()).getPath();
        return GregTech.id(texture.replace("block/material/", "block/pipe/") + (glows(type) ? "_glowing" : ""));
    }

    private static JsonObject model(FluidPipeType type) {
        return JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "minecraft:solid",
                  "diameter": %d,
                  "glowing": %b,
                  "textures": {"side": "%s", "open_end": "%s", "particle": "#side"}
                }""".formatted(type.size().diameter(), glows(type), texture(type, "pipeSide"), texture(type, type.size().form())))
                .getAsJsonObject();
    }

    private static boolean glows(FluidPipeType type) {
        return type.material().hasTag(MaterialTags.GLOWING);
    }

    private static ResourceLocation texture(FluidPipeType type, String name) {
        return GregTech.id("block/material/" + ResourceNames.toSnakeCase(type.material().blockTextureSet())
                + "/" + ResourceNames.toSnakeCase(name));
    }
}
