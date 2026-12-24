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
            addRollingPin(files, material, tree, 'f');
            addRollingPin(files, material, tree, 'k');
        });
    }

    /** @param tool a file or a knife */
    private static void addRollingPin(Map<ResourceLocation, String> files, String material, String tree, char tool) {
        ResourceLocation pin = GTTools.ROLLING_PIN.getId();
        ShapedRecipe.add(files, pin.withSuffix("/" + tree + "_with_" + tool), new ShapedRecipe("  S", " P ", "S " + tool)
                .with('P', ShapedRecipe.item(ResourceLocation.withDefaultNamespace(tree + "_planks")))
                .with('S', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood")))
                .makesTool(pin, material, "Wood"));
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
