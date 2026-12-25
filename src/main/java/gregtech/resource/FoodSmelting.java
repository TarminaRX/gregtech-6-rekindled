package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.food.FoodType;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the furnace recipes of the original in which food goes in or comes out. */
final class FoodSmelting {
    private FoodSmelting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        for (SmeltingRecipes.OldRecipe recipe : ReferenceDataLoader.read("smelting.json", new TypeToken<List<SmeltingRecipes.OldRecipe>>() {})) {
            if (!isFood(recipe.input()) && !isFood(recipe.output())) continue;
            Optional<Item> input = find(recipe.input());
            Optional<Item> output = find(recipe.output());
            if (input.isEmpty() || output.isEmpty()) continue;
            ResourceLocation from = BuiltInRegistries.ITEM.getKey(input.get());
            // Balls of clay have theirs already.
            if (isClay(recipe.input())) continue;
            ResourceLocation file = GregTech.id("recipe/smelting/" + from.getPath() + ".json");
            files.putIfAbsent(file, smelting(from, BuiltInRegistries.ITEM.getKey(output.get()), recipe).toString());
        }
    }

    private static boolean isClay(SmeltingRecipes.OldItem item) {
        return isFood(item) && item.meta() >= 12_310 && item.meta() <= 12_314;
    }

    private static boolean isFood(SmeltingRecipes.OldItem item) {
        return item.item().equals(FoodType.FOOD);
    }

    private static Optional<Item> find(SmeltingRecipes.OldItem old) {
        Optional<Item> item = OldItems.find(old.item(), old.meta()).stream().findFirst();
        if (item.isPresent() || old.prefix() == null) return item;
        return MaterialItemLookup.find(MaterialCatalog.get().form(old.prefix()), MaterialCatalog.get().material(old.material()));
    }

    private static JsonObject smelting(ResourceLocation input, ResourceLocation output, SmeltingRecipes.OldRecipe recipe) {
        JsonObject result = new JsonObject();
        result.addProperty("id", output.toString());
        result.addProperty("count", recipe.output().count());
        JsonObject content = new JsonObject();
        content.addProperty("type", "minecraft:smelting");
        content.addProperty("category", "food");
        content.add("ingredient", ShapedRecipe.item(input));
        content.add("result", result);
        content.addProperty("experience", recipe.experience());
        return content;
    }
}
