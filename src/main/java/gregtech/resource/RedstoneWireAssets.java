package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.ResourceNames;
import gregtech.registry.GTRedstoneWires;
import gregtech.wire.redstone.BareRedstoneWireBlock;
import gregtech.wire.redstone.RedstoneWireType;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and English names of wires for redstone. They draw themselves like pipes, see {@link PipeAssets}. */
final class RedstoneWireAssets {
    private RedstoneWireAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        englishNames.addProperty("itemGroup.gregtech.redstone_wires", "Redstone Wires");
        englishNames.addProperty("tooltip.gregtech.wire.redstone_range", "Range: %s");
        englishNames.addProperty("tooltip.gregtech.wire.redstone_bandwidth", "Bandwidth: %s");
        GTRedstoneWires.wires().forEach(wire -> {
            ResourceLocation id = wire.getId();
            RedstoneWireType type = wire.get().type();
            englishNames.addProperty(Util.makeDescriptionId("block", id), type.definition().displayName());
            JsonObject variants = new JsonObject();
            if (type.insulated()) {
                variants.add("", variant(addModel(files, type, false)));
            } else {
                ResourceLocation dark = addModel(files, type, false);
                ResourceLocation shining = addModel(files, type, true);
                for (int power : BareRedstoneWireBlock.POWER.getPossibleValues()) variants.add("power=" + power, variant(power == 0 ? dark : shining));
            }
            JsonObject states = new JsonObject();
            states.add("variants", variants);
            GeneratedPack.addJson(files, id.withPrefix("blockstates/"), states);
            JsonObject item = new JsonObject();
            item.addProperty("parent", modelOf(type, false).toString());
            GeneratedPack.addJson(files, id.withPrefix("models/item/"), item);
        });
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    private static JsonObject variant(ResourceLocation model) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", model.toString());
        return variant;
    }

    private static ResourceLocation modelOf(RedstoneWireType type, boolean isShining) {
        return GregTech.id("block/redstone_wire/" + textureSet(type) + "/" + type.diameter()
                + (type.insulated() ? "_insulated" : "") + (isShining ? "_shining" : ""));
    }

    private static ResourceLocation addModel(Map<ResourceLocation, String> files, RedstoneWireType type, boolean isShining) {
        ResourceLocation model = modelOf(type, isShining);
        ResourceLocation metal = GregTech.id("block/material/" + textureSet(type) + "/wire");
        ResourceLocation insulation = GregTech.id("block/machine/insulation/");
        GeneratedPack.addJson(files, model.withPrefix("models/"), JsonParser.parseString("""
                {
                  "parent": "minecraft:block/block",
                  "loader": "gregtech:pipe",
                  "render_type": "%s",
                  "diameter": %d,
                  "glowing": %b,
                  "insulated": %b,
                  "textures": {"side": "%s", "open_end": "%s", "insulation": "%s", "particle": "#side"}
                }""".formatted(type.insulated() ? "minecraft:cutout" : "minecraft:solid", type.diameter(), isShining, type.insulated(),
                type.insulated() ? insulation.withSuffix("full") : metal, metal, insulation.withSuffix("tiny"))).getAsJsonObject());
        return model;
    }

    private static String textureSet(RedstoneWireType type) {
        return ResourceNames.toSnakeCase(type.material().blockTextureSet());
    }
}
