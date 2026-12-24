package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees.TreeBlocks;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Creates the recipes that turn the wood of our own trees into planks and parts, see {@code Loader_Recipes_Woods}.
 *
 * <p>Two planks above each other give the four sticks of vanilla, not two of their own wood.
 */
final class TreeCrafting {
    private final Map<ResourceLocation, String> files;
    private final TreeBlocks tree;
    private final Material material;

    private TreeCrafting(Map<ResourceLocation, String> files, TreeBlocks tree) {
        this.files = files;
        this.tree = tree;
        material = MaterialCatalog.get().material(tree.type().material());
    }

    static void addTo(Map<ResourceLocation, String> files, TreeBlocks tree) {
        TreeCrafting crafting = new TreeCrafting(files, tree);
        crafting.addPlanks();
        crafting.addBark();
        crafting.addParts();
        crafting.addRawToolHeads();
        crafting.addRollingPin("file", "  S", " X ", "S f");
        crafting.addRollingPin("knife", "  S", " X ", "S k");
    }

    private void addPlanks() {
        addPlanks(tree.log(), "log", 2, 4);
        addPlanks(tree.bark(), "bark_log", 2, 4);
        addPlanks(tree.beam(), "beam", 3, 5);
        ResourceLocation planks = tree.planks().getId();
        ResourceLocation slab = tree.slab().getId();
        add(planks, "slabs", new ShapedRecipe("X", "X").with('X', item(tree.slab())).makes(planks, 1));
        add(slab, "planks", new ShapedRecipe("vX").with('X', item(tree.planks())).makes(slab, 2));
        ResourceLocation stairs = ResourceLocation.withDefaultNamespace("oak_stairs");
        ResourceLocation stairsRecipe = GregTech.id("oak_stairs/" + tree.type().name());
        add(stairsRecipe, "planks", new ShapedRecipe("vX", "XX").with('X', item(tree.planks())).makes(stairs, 4));
        add(stairsRecipe, "slabs", new ShapedRecipe("vX", "XX").with('X', item(tree.slab())).makes(stairs, 2));
    }

    private void addPlanks(DeferredBlock<?> wood, String name, int byHand, int withSaw) {
        ResourceLocation planks = tree.planks().getId();
        add(planks, name, ShapedRecipe.shapeless(planks, byHand, item(wood)));
        add(planks, name + "_with_saw", new ShapedRecipe("s", "X").with('X', item(wood)).makes(planks, withSaw));
    }

    /** One pile of bark is enough for up to four logs, a small one for one. */
    private void addBark() {
        ResourceLocation bark = tree.bark().getId();
        for (int logs = 1; logs <= 4; logs++) addBark(bark, logs, "dust", logs + "_logs");
        addBark(bark, 1, "dustSmall", "small_dust");
    }

    private void addBark(ResourceLocation bark, int logs, String dust, String name) {
        JsonElement[] ingredients = Stream.concat(
                Stream.of(ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form(dust), "Bark"))),
                IntStream.range(0, logs).mapToObj(i -> item(tree.log()))).toArray(JsonElement[]::new);
        add(bark, name, ShapedRecipe.shapeless(bark, logs, ingredients));
    }

    private void addParts() {
        addPart("stickLong", 2, "log", tree.log(), "sXf");
        addPart("stickLong", 2, "bark_log", tree.bark(), "sXf");
        addPart("stickLong", 3, "beam", tree.beam(), "sXf");
        addPart("stick", 2, "s", "X");
        addPart("toolHeadHammer", 1, "XX ", "XXg", "XXv");
        // These two are mirror images of each other.
        addExactPart("gearGtSmall", 1, "X ", " s");
        addExactPart("casingSmall", 2, " X", "s ");
        addPart("plateTiny", 9, "s ", " X");
        addPart("ring", 4, "X ", " k");
        addPart("round", 9, "X ", "fk");
        MaterialForm gear = MaterialCatalog.get().form("gearGt");
        ResourceLocation id = idOf(gear);
        add(id, tree.type().name() + "_planks", new ShapedRecipe("BXB", "XsX", "BXB").with('X', item(tree.planks()))
                .with('B', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("bolt"), material.name()))).makes(id, 1));
    }

    private void addRawToolHeads() {
        addPart("toolHeadRawArrow", 4, "  X", "r v");
        addPart("toolHeadRawSword", 1, " X ", "rXv");
        addPart("toolHeadRawPickaxe", 1, "XXX", "rgv");
        addPart("toolHeadRawShovel", 1, "rXv");
        addPart("toolHeadRawSpade", 1, " X ", "r v");
        addPart("toolHeadRawAxe", 1, " XX", "rXv");
        addPart("toolHeadRawHoe", 1, " XX", "r v");
        addPart("toolHeadRawSense", 1, "XXX", "   ", "r v");
        addPart("toolHeadRawPlow", 1, "XXX", "XXX", "r v");
    }

    private void addRollingPin(String tool, String... pattern) {
        ResourceLocation rollingPin = GTTools.ROLLING_PIN.getId();
        ShapedRecipe.add(files, rollingPin.withSuffix("/" + ResourceNames.toSnakeCase(material.name()) + "_with_" + tool), new ShapedRecipe(pattern)
                .with('X', item(tree.planks()))
                .with('S', ShapedRecipe.tag(MaterialItemTags.tagOf(MaterialCatalog.get().form("stick"), "AnyWood")))
                .makesTool(rollingPin, material.name(), "Wood"));
    }

    private void addPart(String form, int count, String... pattern) {
        addPart(form, count, "planks", tree.planks(), pattern);
    }

    private void addExactPart(String form, int count, String... pattern) {
        ResourceLocation part = idOf(MaterialCatalog.get().form(form));
        add(part, tree.type().name() + "_planks", new ShapedRecipe(pattern).with('X', item(tree.planks())).makesExactly(part, count));
    }

    private void addPart(String form, int count, String name, DeferredBlock<?> ingredient, String... pattern) {
        ResourceLocation part = idOf(MaterialCatalog.get().form(form));
        add(part, tree.type().name() + "_" + name, new ShapedRecipe(pattern).with('X', item(ingredient)).makes(part, count));
    }

    private ResourceLocation idOf(MaterialForm form) {
        return GregTech.id(ResourceNames.itemPath(form, material));
    }

    private void add(ResourceLocation result, String from, JsonObject recipe) {
        ShapedRecipe.add(files, result.withSuffix("_from_" + from), recipe);
    }

    private static JsonObject item(DeferredBlock<?> block) {
        return ShapedRecipe.item(block.getId());
    }
}
