package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTools;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolMaterials;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the models of tools and of their layers. Some tool materials have no item in the form a layer borrows. */
public final class ToolAssets {
    /** The original draws a tool without materials like this. */
    public static final ToolMaterials FALLBACK = ToolMaterials.of("Steel", "Spruce");

    private ToolAssets() {}

    /** The model of one layer, which is also the place of its texture. */
    public static ResourceLocation modelOf(ToolLayer layer, ToolMaterials materials) {
        return layer.form()
                .map(form -> MaterialAssets.sharedModel(form, layer.part().of(materials)))
                .orElseGet(() -> layer.picture().orElseThrow());
    }

    /** The models of all layers in all materials. */
    public static Stream<ResourceLocation> layerModels() {
        return GTTools.all().stream()
                .flatMap(tool -> tool.get().properties().layers().stream())
                .distinct()
                .flatMap(layer -> layer.picture().map(Stream::of).orElseGet(() -> MaterialCatalog.get().materials().stream()
                        .map(material -> modelOf(layer, new ToolMaterials(material, material)))))
                .distinct();
    }

    static Map<ResourceLocation, String> create() {
        Map<ResourceLocation, String> files = new HashMap<>();
        layerModels().forEach(model ->
                GeneratedPack.addJson(files, model.withPrefix("models/"), MaterialAssets.tintedModel(model)));
        GTTools.all().forEach(tool -> GeneratedPack.addJson(
                files, tool.getId().withPrefix("models/item/"), withoutMaterials(tool.get().properties().layers())));
        ResourceLocation thermometer = GTTools.THERMOMETER.getId();
        GeneratedPack.addJson(files, thermometer.withPrefix("models/item/"),
                GeneratedPack.flatItemModel(thermometer.withPrefix("item/tool/")));
        return files;
    }

    /** Shown in the creative tab. It also decides how a tool is held. */
    private static JsonObject withoutMaterials(List<ToolLayer> layers) {
        JsonObject textures = new JsonObject();
        for (int i = 0; i < layers.size(); i++) {
            ResourceLocation texture = modelOf(layers.get(i), FALLBACK);
            textures.addProperty("layer" + 2 * i, texture.toString());
            textures.addProperty("layer" + (2 * i + 1), texture.withSuffix("_overlay").toString());
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/handheld");
        model.add("textures", textures);
        return model;
    }
}
