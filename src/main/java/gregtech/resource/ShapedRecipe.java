package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.registry.GTCasings;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTPipes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the JSON of crafting recipes, nearly all of them shaped.
 *
 * <p>As in the original, small letters in a pattern are tools, which stay in the grid and wear.
 */
final class ShapedRecipe {
    private static final Map<Character, String> TOOLS = Map.ofEntries(
            Map.entry('d', "screwdriver"),
            Map.entry('f', "file"),
            Map.entry('g', "hand_drill"),
            Map.entry('h', "hard_hammer"),
            Map.entry('k', "knife"),
            Map.entry('r', "soft_hammer"),
            Map.entry('s', "saw"),
            Map.entry('v', "saw_axe"),
            Map.entry('w', "wrench"),
            Map.entry('x', "wire_cutter"),
            Map.entry('y', "chisel"),
            Map.entry('z', "bending_cylinder"));

    private final JsonArray rows = new JsonArray();
    private final JsonObject key = new JsonObject();

    /** @param pattern rows of equal length; every letter that is not a tool needs an ingredient */
    ShapedRecipe(List<String> pattern) {
        pattern.forEach(rows::add);
        String.join("", pattern).chars().filter(Character::isLowerCase).forEach(letter -> {
            String tool = TOOLS.get((char) letter);
            if (tool == null) throw new IllegalArgumentException("No tool has the letter " + (char) letter);
            with((char) letter, tag(GTTools.usableAs(tool).location()));
        });
    }

    ShapedRecipe(String... pattern) {
        this(List.of(pattern));
    }

    /** @param ingredient an item, a tag, or an array of either */
    ShapedRecipe with(char letter, JsonElement ingredient) {
        key.add(String.valueOf(letter), ingredient);
        return this;
    }

    JsonObject makes(ResourceLocation item, int count) {
        JsonObject result = new JsonObject();
        result.addProperty("id", item.toString());
        result.addProperty("count", count);
        return create("misc", result);
    }

    /** Like {@link #makes}, but the pattern does not work mirrored, see {@link gregtech.recipe.ExactShapedRecipe}. */
    JsonObject makesExactly(ResourceLocation item, int count) {
        JsonObject recipe = makes(item, count);
        recipe.addProperty("type", GTTools.EXACT_SHAPED_SERIALIZER.getId().toString());
        return recipe;
    }

    /** Makes a tool in one piece, without assembling it from a head and a handle. */
    JsonObject makesTool(ResourceLocation tool, String head, String handle) {
        JsonObject materials = new JsonObject();
        materials.addProperty("head", head);
        materials.addProperty("handle", handle);
        JsonObject components = new JsonObject();
        components.add(GTDataComponents.TOOL_MATERIALS.getId().toString(), materials);

        JsonObject result = new JsonObject();
        result.addProperty("id", tool.toString());
        result.add("components", components);
        return create("equipment", result);
    }

    /** Makes a tool of whatever rock is used for the letter X, see {@link gregtech.tool.RockToolRecipe}. */
    JsonObject makesRockTool(ResourceLocation tool, String handle, JsonArray rocks) {
        key.add("X", rocks);
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", GTTools.ROCK_TOOL_SERIALIZER.getId().toString());
        recipe.addProperty("tool", tool.toString());
        recipe.addProperty("handle", handle);
        recipe.add("pattern", rows);
        recipe.add("key", key);
        return recipe;
    }

    private JsonObject create(String category, JsonObject result) {
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:crafting_shaped");
        recipe.addProperty("category", category);
        recipe.add("pattern", rows);
        recipe.add("key", key);
        recipe.add("result", result);
        return recipe;
    }

    /** A recipe in which the places of the ingredients do not matter. */
    static JsonObject shapeless(ResourceLocation item, int count, JsonElement... ingredients) {
        JsonObject result = new JsonObject();
        result.addProperty("id", item.toString());
        result.addProperty("count", count);
        JsonArray all = new JsonArray();
        for (JsonElement ingredient : ingredients) all.add(ingredient);
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:crafting_shapeless");
        recipe.addProperty("category", "misc");
        recipe.add("ingredients", all);
        recipe.add("result", result);
        return recipe;
    }

    static void add(Map<ResourceLocation, String> files, ResourceLocation id, JsonObject recipe) {
        ResourceLocation file = id.withPrefix("recipe/");
        if (files.containsKey(file.withSuffix(".json"))) throw new IllegalStateException("Two recipes named " + id);
        GeneratedPack.addJson(files, file, recipe);
    }

    static JsonObject tag(ResourceLocation tag) {
        JsonObject ingredient = new JsonObject();
        ingredient.addProperty("tag", tag.toString());
        return ingredient;
    }

    static JsonObject item(ResourceLocation item) {
        JsonObject ingredient = new JsonObject();
        ingredient.addProperty("item", item.toString());
        return ingredient;
    }

    /** A form of a material: its tag for our own items, or the vanilla item that stands in for one. */
    static Optional<JsonObject> materialItem(MaterialForm form, Material material) {
        if (GTMaterialItems.find(form, material).isPresent() || GTCasings.find(form, material).isPresent()
                || GTPipes.find(form, material).isPresent()) {
            return Optional.of(tag(MaterialItemTags.tagOf(form, material.name())));
        }
        return MaterialItemLookup.find(form, material).map(item -> item(BuiltInRegistries.ITEM.getKey(item)));
    }
}
