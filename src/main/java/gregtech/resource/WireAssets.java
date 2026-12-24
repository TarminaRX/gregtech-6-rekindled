package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTWires;
import gregtech.wire.WireType;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and English names of wires and cables. They draw themselves like pipes, see {@link PipeAssets}. */
final class WireAssets {
    private static final String INSULATION = "block/machine/insulation/";

    private WireAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTWires.wires().forEach(wire -> {
            ResourceLocation id = wire.getId();
            WireType type = wire.get().type();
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

    private static ResourceLocation modelOf(WireType type) {
        return GregTech.id("block/wire/" + textureSet(type) + "/" + type.diameter()
                + (type.insulated() ? "_insulated" : "") + (glows(type) ? "_glowing" : ""));
    }

    private static JsonObject model(WireType type) {
        ResourceLocation metal = GregTech.id("block/material/" + textureSet(type) + "/wire");
        return JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "%s",
                  "diameter": %d,
                  "glowing": %b,
                  "insulated": %b,
                  "textures": {"side": "%s", "open_end": "%s", "insulation": "%s", "particle": "#side"}
                }""".formatted(type.insulated() ? "minecraft:cutout" : "minecraft:solid", type.diameter(), glows(type), type.insulated(),
                type.insulated() ? GregTech.id(INSULATION + "full") : metal, metal, GregTech.id(INSULATION + insulationAround(type.diameter()))))
                .getAsJsonObject();
    }

    /** The picture of insulation around an open end. The limits are those of the original, for its sizes of pipes. */
    private static String insulationAround(int diameter) {
        if (diameter < 6) return "tiny";
        if (diameter < 8) return "small";
        if (diameter < 12) return "medium";
        return diameter < 16 ? "large" : "huge";
    }

    private static boolean glows(WireType type) {
        return type.material().hasTag(MaterialTags.GLOWING);
    }

    private static String textureSet(WireType type) {
        return ResourceNames.toSnakeCase(type.material().blockTextureSet());
    }
}
