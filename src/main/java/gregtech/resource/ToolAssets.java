package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.tool.BuilderWandItem;
import gregtech.tool.GemPickaxeItem;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolLayer;
import gregtech.tool.ToolMaterials;
import gregtech.tool.UniversalSpadeItem;
import gregtech.tool.electric.ElectricToolItem;
import gregtech.tool.gun.Guns;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Creates the models of tools and of their layers. Some tool materials have no item in the form a layer borrows. */
public final class ToolAssets {
    /** The original draws a tool without materials like this. */
    public static final ToolMaterials FALLBACK = ToolMaterials.of("Steel", "Spruce");
    private static final ToolMaterials ELECTRIC_FALLBACK = ToolMaterials.of("Steel", "StainlessSteel");

    private static final ToolMaterials GEM_PICKAXE_FALLBACK = ToolMaterials.of("Diamond", "Spruce");
    private static final ToolMaterials WAND_FALLBACK = ToolMaterials.of("Heliodor", "WoodScorched");
    private static final ToolMaterials UNIVERSAL_SPADE_FALLBACK = ToolMaterials.of("Steel", "Steel");

    private ToolAssets() {}

    /** All tools that are drawn in layers. */
    public static Stream<DeferredItem<? extends MaterialToolItem>> tools() {
        return Stream.of(GTTools.all(), GTMoreTools.all(), GTElectricTools.all(), Guns.tools()).flatMap(List::stream);
    }

    /** What a tool without materials looks like. */
    public static ToolMaterials fallbackOf(MaterialToolItem tool) {
        if (tool instanceof ElectricToolItem) return ELECTRIC_FALLBACK;
        if (tool instanceof GemPickaxeItem) return GEM_PICKAXE_FALLBACK;
        if (tool instanceof BuilderWandItem) return WAND_FALLBACK;
        return tool instanceof UniversalSpadeItem ? UNIVERSAL_SPADE_FALLBACK : FALLBACK;
    }

    /** The model of one layer, which is also the place of its texture. */
    public static ResourceLocation modelOf(ToolLayer layer, ToolMaterials materials) {
        return layer.form()
                .map(form -> MaterialAssets.sharedModel(form, layer.part().of(materials)))
                .orElseGet(() -> layer.picture().orElseThrow());
    }

    /** The models of all layers in all materials. */
    public static Stream<ResourceLocation> layerModels() {
        return tools()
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
        tools().forEach(tool -> GeneratedPack.addJson(
                files, tool.getId().withPrefix("models/item/"), withoutMaterials(tool.get())));
        ResourceLocation thermometer = GTTools.THERMOMETER.getId();
        GeneratedPack.addJson(files, thermometer.withPrefix("models/item/"),
                GeneratedPack.flatItemModel(thermometer.withPrefix("item/tool/")));
        return files;
    }

    /** Those of the tools in {@link GTTools} are in a file. */
    static void addNamesTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTMoreTools.entries().forEach(entry -> {
            String key = entry.item().get().getDescriptionId();
            names.addProperty(key, entry.name());
            if (!entry.tooltip().isEmpty()) names.addProperty(key + ".tooltip", entry.tooltip());
        });
        names.addProperty("tooltip.gregtech.tool.spark_chance", "Ignites a Fire with a Chance of %s%%");
        names.addProperty("tooltip.gregtech.sneak_to_switch", "Sneak Rightclick to switch Mode");
        GeneratedPack.addEnglishNames(files, names);
    }

    /** Shown in the creative tab. It also decides how a tool is held. */
    private static JsonObject withoutMaterials(MaterialToolItem tool) {
        List<ToolLayer> layers = tool.properties().layers();
        JsonObject textures = new JsonObject();
        for (int i = 0; i < layers.size(); i++) {
            ResourceLocation texture = modelOf(layers.get(i), fallbackOf(tool));
            textures.addProperty("layer" + 2 * i, texture.toString());
            textures.addProperty("layer" + (2 * i + 1), texture.withSuffix("_overlay").toString());
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/handheld");
        model.add("textures", textures);
        return model;
    }
}
