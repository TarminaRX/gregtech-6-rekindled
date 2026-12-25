package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Compares the recipes of boxinators, unboxinators and autocrafters slot by slot with the exported ones. */
@ExtendWith(EphemeralTestServerProvider.class)
class BoxingCraftingTest {
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    @Test
    void recipesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<String, String> expected = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output")
                && recipe.getAsJsonObject("output").get("item").getAsString().equals(OldItems.MACHINES))) {
            Set<Item> machine = OldItems.find(OldItems.MACHINES, recipe.getAsJsonObject("output").get("meta").getAsInt());
            if (machine.isEmpty()) continue;
            String path = BuiltInRegistries.ITEM.getKey(machine.iterator().next()).getPath();
            if (!path.matches("(boxinator|unboxinator|autocrafter)/.*")) continue;
            expected.put(path, recipe.get("width").getAsInt() + " wide: "
                    + ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(BoxingCraftingTest::ingredient).toList());
        }
        Map<ResourceLocation, String> files = new HashMap<>();
        BoxingCrafting.addTo(files);
        Map<String, String> actual = new TreeMap<>();
        files.forEach((file, content) -> actual.put(file.getPath().replaceAll("^recipe/|\\.json$", ""), describe(JsonParser.parseString(content).getAsJsonObject())));
        assertEquals(15, expected.size());
        assertEquals(expected, actual);
    }

    /** Boxinators and unboxinators only differ in which side everything lies on. */
    @Test
    void everyGridMakesItsOwnMachine(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BoxingCrafting.addTo(files);
        assertEquals(15, files.size());
        files.forEach((file, content) -> {
            JsonObject recipe = JsonParser.parseString(content).getAsJsonObject();
            List<ItemStack> grid = new ArrayList<>();
            JsonArray rows = recipe.getAsJsonArray("pattern");
            for (JsonElement row : rows) {
                for (char letter : row.getAsString().toCharArray()) {
                    grid.add(Ingredient.CODEC.parse(JsonOps.INSTANCE, recipe.getAsJsonObject("key").get(String.valueOf(letter))).getOrThrow().getItems()[0]);
                }
            }
            ItemStack made = Crafting.craft(server, rows.get(0).getAsString().length(), rows.size(), grid.toArray(ItemStack[]::new));
            assertEquals(recipe.getAsJsonObject("result").get("id").getAsString(), BuiltInRegistries.ITEM.getKey(made.getItem()).toString());
        });
    }

    private static String describe(JsonObject recipe) {
        List<String> inputs = new ArrayList<>();
        int width = 0;
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            width = row.getAsString().length();
            for (char letter : row.getAsString().toCharArray()) {
                JsonObject choice = recipe.getAsJsonObject("key").getAsJsonObject(String.valueOf(letter));
                inputs.add(choice.has("tag") ? "#" + choice.get("tag").getAsString() : choice.get("item").getAsString());
            }
        }
        for (String input : inputs) {
            if (!input.startsWith("#") || input.contains("circuits/")) continue;
            assertFalse(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(input.substring(1)))).isEmpty(), input);
        }
        return width + " wide: " + inputs;
    }

    private static String ingredient(JsonElement input) {
        JsonObject stack = input.getAsJsonObject();
        if (!stack.has("ore")) {
            return BuiltInRegistries.ITEM.getKey(OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).iterator().next()).toString();
        }
        String name = stack.get("ore").getAsString();
        if (name.equals("craftingToolWrench")) return "#" + GTTools.usableAs("wrench").location();
        if (name.startsWith("gt:circuit")) return "#" + CircuitTags.atLeast(Integer.parseInt(name.substring("gt:circuit".length())));
        MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> name.startsWith(candidate.name())).findFirst().orElseThrow();
        return "#" + MaterialItemTags.tagOf(form, name.substring(form.name().length()));
    }
}
