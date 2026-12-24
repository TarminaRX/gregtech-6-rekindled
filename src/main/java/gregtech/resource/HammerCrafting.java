package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.registry.GTMaterialItems;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Builds the JSON of crafting recipes that need a hard hammer. */
final class HammerCrafting {
    private HammerCrafting() {}

    /** @param pattern rows with {@code h} for the hammer and {@code X} for the other ingredient */
    static JsonObject shaped(JsonObject ingredient, ResourceLocation result, String... pattern) {
        JsonArray rows = new JsonArray();
        for (String row : pattern) rows.add(row);

        JsonObject key = new JsonObject();
        key.add("X", ingredient);
        key.add("h", tag(GTTools.HARD_HAMMERS.location()));

        JsonObject output = new JsonObject();
        output.addProperty("id", result.toString());

        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:crafting_shaped");
        recipe.addProperty("category", "equipment");
        recipe.add("pattern", rows);
        recipe.add("key", key);
        recipe.add("result", output);
        return recipe;
    }

    static void add(Map<ResourceLocation, String> files, ResourceLocation id, JsonObject recipe) {
        GeneratedPack.addJson(files, id.withPrefix("recipe/"), recipe);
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
    static JsonObject materialItem(MaterialForm form, Material material) {
        if (GTMaterialItems.find(form, material).isPresent()) return tag(MaterialItemTags.tagOf(form, material));
        return MaterialItemLookup.find(form, material)
                .map(item -> item(BuiltInRegistries.ITEM.getKey(item)))
                .orElseThrow(() -> new IllegalArgumentException("No item: " + form.name() + " of " + material.name()));
    }
}
