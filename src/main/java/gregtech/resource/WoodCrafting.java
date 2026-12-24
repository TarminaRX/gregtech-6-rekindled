package gregtech.resource;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the recipes that turn the wood of vanilla trees into parts. */
final class WoodCrafting {
    /** The trees that existed in 1.7.10, by the name of their material. */
    private static final Map<String, String> VANILLA_TREES = Map.of(
            "Oak", "oak", "Spruce", "spruce", "Birch", "birch",
            "Junglewood", "jungle", "Acacia", "acacia", "DarkOak", "dark_oak");

    private WoodCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        VANILLA_TREES.forEach((material, tree) -> {
            add(files, "toolHeadHammer", 1, material, tree + "_planks", "XX ", "XXg", "XXv");
            add(files, "stick", 2, material, tree + "_planks", "s", "X");
            add(files, "ring", 4, material, tree + "_planks", "X ", " k");
            add(files, "stickLong", 2, material, tree + "_log", "sXf");
            add(files, "plateTiny", 9, material, tree + "_planks", "s ", " X");
            add(files, "round", 9, material, tree + "_planks", "X ", "fk");
            add(files, "gearGtSmall", 1, material, tree + "_planks", "X ", " s");
            addGear(files, material, tree + "_planks");
            addRollingPin(files, material, tree + "_planks", "file", "  S", " X ", "S f");
            addRollingPin(files, material, tree + "_planks", "knife", "  S", " X ", "S k");
        });
    }

    private static void addGear(Map<ResourceLocation, String> files, String material, String planks) {
        MaterialCatalog catalog = MaterialCatalog.get();
        ResourceLocation gear = GregTech.id(ResourceNames.itemPath(catalog.form("gearGt"), catalog.material(material)));
        ShapedRecipe.add(files, gear.withSuffix("_from_" + planks), new ShapedRecipe("BXB", "XsX", "BXB")
                .with('X', ShapedRecipe.item(ResourceLocation.withDefaultNamespace(planks)))
                .with('B', ShapedRecipe.tag(MaterialItemTags.tagOf(catalog.form("bolt"), material)))
                .makes(gear, 1));
    }

    private static void addRollingPin(Map<ResourceLocation, String> files, String material, String planks, String tool,
                                      String... pattern) {
        ResourceLocation rollingPin = GTTools.ROLLING_PIN.getId();
        ShapedRecipe.add(files, rollingPin.withSuffix("/" + ResourceNames.toSnakeCase(material) + "_with_" + tool),
                new ShapedRecipe(pattern)
                        .with('X', ShapedRecipe.item(ResourceLocation.withDefaultNamespace(planks)))
                        .with('S', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood")))
                        .makesTool(rollingPin, material, "Wood"));
    }

    private static void add(Map<ResourceLocation, String> files, String formName, int count, String material,
                            String ingredient, String... pattern) {
        MaterialForm form = MaterialCatalog.get().form(formName);
        ResourceLocation part = GregTech.id(ResourceNames.itemPath(form, MaterialCatalog.get().material(material)));
        ShapedRecipe.add(files, part.withSuffix("_from_" + ingredient), new ShapedRecipe(pattern)
                .with('X', ShapedRecipe.item(ResourceLocation.withDefaultNamespace(ingredient)))
                .makes(part, count));
    }
}
