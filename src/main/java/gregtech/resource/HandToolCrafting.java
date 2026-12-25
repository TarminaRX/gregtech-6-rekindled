package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** Creates the recipes of plungers, pincers and scissors, and of what is cut with scissors. None of them works mirrored. */
final class HandToolCrafting {
    private static final Predicate<Material> TOOL = material -> !material.isReplaced() && !material.hasTag(MaterialTags.ANTIMATTER)
            && material.toolTypes() > 0 && !material.name().equals("Wood");
    private static final Predicate<Material> ADVANCED = TOOL.and(material -> material.toolTypes() >= 2);
    private static final Predicate<Material> CUTTING = ADVANCED.and(material ->
            !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY));

    /** @param relatedForm the original only makes the tool of what it has this form of */
    private record Recipe(DeferredItem<? extends MaterialToolItem> tool, String relatedForm, Predicate<Material> condition,
                          Map<Character, String> ingredients, String... pattern) {}

    private static final List<Recipe> RECIPES = List.of(
            new Recipe(GTTools.PLUNGER, "toolHeadWrench", TOOL, Map.of('S', "stick"), "xVV", " SV", "S f"),
            new Recipe(GTTools.PINCERS, "toolHeadWrench", ADVANCED, Map.of('X', "plateCurved", 'T', "screw", 'S', "stick"), "XhX", " T ", "SdS"),
            new Recipe(GTTools.SCISSORS, "toolHeadSword", CUTTING, Map.of('P', "plate", 'T', "screw", 'O', "ring"), "PfP", " T ", "OdO"),
            new Recipe(GTTools.SCISSORS, "toolHeadSword", CUTTING, Map.of('C', "plateGem", 'T', "screw", 'O', "ring"), "CfC", " T ", "OdO"));

    private HandToolCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addTools(files);
        CoverCrafting.addPressureValve(files);
        JsonObject scissors = ShapedRecipe.tag(GTTools.usableAs("scissors").location());
        JsonObject paper = ShapedRecipe.item(BuiltInRegistries.ITEM.getKey(Items.PAPER));
        ResourceLocation nameTag = BuiltInRegistries.ITEM.getKey(Items.NAME_TAG);
        ShapedRecipe.add(files, GregTech.id("name_tag"), new ShapedRecipe(" S", "PX")
                .with('S', ShapedRecipe.tag(Tags.Items.STRINGS.location())).with('P', paper).with('X', scissors).makes(nameTag, 1));
        MaterialItemLookup.find(form("plateTiny"), MaterialCatalog.get().material("Paper")).map(BuiltInRegistries.ITEM::getKey).ifPresent(slip ->
                ShapedRecipe.add(files, slip.withSuffix("_from_scissors"), new ShapedRecipe("X ", " P").with('X', scissors).with('P', paper).makesExactly(slip, 9)));
    }

    static void addTools(Map<ResourceLocation, String> files) {
        for (Recipe recipe : RECIPES) {
            MaterialCatalog.get().materials().stream().filter(recipe.condition)
                    .filter(material -> MaterialItemLookup.find(form(recipe.relatedForm), material).isPresent())
                    .forEach(material -> add(files, recipe, material));
        }
    }

    private static void add(Map<ResourceLocation, String> files, Recipe recipe, Material material) {
        ShapedRecipe shape = new ShapedRecipe(recipe.pattern);
        for (Map.Entry<Character, String> ingredient : recipe.ingredients.entrySet()) {
            Optional<JsonObject> item = ShapedRecipe.materialItem(form(ingredient.getValue()), material);
            if (item.isEmpty()) return;
            shape.with(ingredient.getKey(), item.get());
        }
        if (recipe.tool == GTTools.PLUNGER) shape.with('V', ShapedRecipe.tag(MaterialItemTags.tagOf(form("plate"), "AnyRubber")));
        JsonObject made = shape.makesTool(recipe.tool.getId(), material.name(), material.name());
        made.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
        ShapedRecipe.add(files, recipe.tool.getId().withSuffix("/" + ResourceNames.toSnakeCase(material.name())
                + (recipe.ingredients.containsKey('C') ? "_from_gem" : "")), made);
    }

    private static MaterialForm form(String name) {
        return MaterialCatalog.get().form(name);
    }
}
