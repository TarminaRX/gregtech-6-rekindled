package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.fluid.FluidDefinition;
import gregtech.fluid.world.WorldFluidKind;
import gregtech.material.ResourceNames;
import gregtech.registry.GTFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.common.Tags;

import java.util.Map;

/** Creates the English names and tags of the fluids, and knows where their textures are. */
public final class FluidAssets {
    private static final String MATERIAL_ICONS = "gregtech:materialicons/";
    private static final String OWN_ICONS = "gregtech:fluids/";

    private FluidAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject englishNames = new JsonObject();
        GTFluids.own().forEach(fluid -> englishNames.addProperty(
                fluid.get().getFluidType().getDescriptionId(), fluid.get().definition().displayName()));
        GeneratedPack.addEnglishNames(files, englishNames);
    }

    static void addTagsTo(Map<ResourceLocation, String> files) {
        JsonArray gases = new JsonArray();
        GTFluids.own().stream().filter(fluid -> fluid.get().definition().gaseous())
                .forEach(fluid -> gases.add(fluid.getId().toString()));
        TagFiles.add(files, "tags/fluid/", Tags.Fluids.GASEOUS.location(), gases);

        // Swimming, fishing, farming and much more depend on this tag.
        JsonArray waters = new JsonArray();
        for (WorldFluidKind kind : WorldFluidKind.values()) {
            if (!kind.isWater()) continue;
            waters.add(BuiltInRegistries.FLUID.getKey(kind.source()).toString());
            waters.add(BuiltInRegistries.FLUID.getKey(kind.flowing()).toString());
        }
        TagFiles.add(files, "tags/fluid/", FluidTags.WATER.location(), waters);
    }

    static ResourceLocation textureOf(String originalName) {
        return textureOf(GTFluids.definition(originalName));
    }

    /** Most fluids have a texture of their own. Molten metals and vapours use that of their material's texture set. */
    public static ResourceLocation textureOf(FluidDefinition fluid) {
        String texture = fluid.texture();
        if (texture.startsWith(OWN_ICONS)) return GregTech.id("block/fluid/" + texture.substring(OWN_ICONS.length()).replace(' ', '_'));
        if (!texture.startsWith(MATERIAL_ICONS)) throw new IllegalArgumentException("Unknown texture: " + texture);
        String[] setAndName = texture.substring(MATERIAL_ICONS.length()).split("/");
        return GregTech.id("block/material/" + ResourceNames.toSnakeCase(setAndName[0]) + "/" + setAndName[1]);
    }
}
