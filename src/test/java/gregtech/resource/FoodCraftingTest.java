package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.TestLevels;
import gregtech.food.FoodType;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Crafts and smelts all food like the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class FoodCraftingTest {
    /** Members of the original's groups. */
    private static final Map<String, List<ItemStack>> GROUPS = new HashMap<>();

    private static void readGroups() {
        for (JsonObject group : ReferenceRecipes.readMatching("oredict.json.gz", group -> true)) {
            List<ItemStack> items = new ArrayList<>();
            group.getAsJsonArray("items").forEach(item -> find(item.getAsJsonObject()).ifPresent(found -> items.add(new ItemStack(found))));
            GROUPS.put(group.get("name").getAsString(), items);
        }
        // Vanilla keeps its own recipe for leads of slime. Fibers are not string for vanilla.
        GROUPS.get("slimeball").removeIf(slime -> slime.is(Items.SLIME_BALL));
        GROUPS.put("itemString", List.of(new ItemStack(Items.STRING)));
        GROUPS.put("craftingToolKnife", List.of(tool(GTTools.KNIFE.get())));
        GROUPS.put("craftingToolRollingPin", List.of(tool(GTTools.ROLLING_PIN.get())));
    }

    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    private static Optional<Item> find(JsonObject old) {
        Optional<Item> item = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt()).stream().findFirst();
        if (item.isPresent() || !old.has("prefix")) return item;
        return MaterialItemLookup.find(MaterialCatalog.get().form(old.get("prefix").getAsString()), MaterialCatalog.get().material(old.get("material").getAsString()));
    }

    private static List<ItemStack> choices(JsonElement input) {
        if (input.isJsonNull()) return List.of(ItemStack.EMPTY);
        JsonObject old = input.getAsJsonObject();
        return old.has("ore") ? GROUPS.getOrDefault(old.get("ore").getAsString(), List.of()) : find(old).map(ItemStack::new).stream().toList();
    }

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        readGroups();
        List<String> different = new ArrayList<>();
        Map<String, Integer> waiting = new TreeMap<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", FoodCraftingTest::isAboutFood)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Optional<Item> expected = find(output);
            List<List<ItemStack>> choices = new ArrayList<>();
            recipe.getAsJsonArray("inputs").forEach(input -> choices.add(choices(input)));
            if (expected.isEmpty() || choices.stream().anyMatch(List::isEmpty)) {
                String missing = expected.isEmpty() ? output.get("meta").getAsString() : Stream.of("foodKetchup", "foodHeavycream", "foodBarbecuesauce")
                        .filter(name -> recipe.toString().contains(name)).findFirst().orElse(recipe.get("inputs").toString());
                waiting.merge(missing.contains("bale") || missing.contains("itemGrass") ? "bales" : missing, 1, Integer::sum);
                continue;
            }
            boolean isShaped = recipe.get("type").getAsString().equals("shaped");
            int most = choices.stream().mapToInt(List::size).max().orElseThrow();
            for (int choice = 0; choice < most; choice++) {
                int number = choice;
                ItemStack[] grid = choices.stream().map(stacks -> stacks.get(number % stacks.size()).copy()).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : 3, isShaped ? recipe.get("height").getAsInt() : 3,
                        isShaped ? grid : filled(grid));
                if (!result.is(expected.get()) || result.getCount() != output.get("count").getAsInt()) different.add(List.of(grid) + " makes " + result + " instead of " + output);
            }
            same++;
        }
        assertEquals("", String.join("\n", different));
        Growth.check(Map.of("bales", 9, "foodBarbecuesauce", 1, "foodHeavycream", 1, "foodKetchup", 5), waiting, 98, same);
    }

    private static ItemStack[] filled(ItemStack[] ingredients) {
        ItemStack[] grid = new ItemStack[9];
        for (int slot = 0; slot < grid.length; slot++) grid[slot] = slot < ingredients.length ? ingredients[slot] : ItemStack.EMPTY;
        return grid;
    }

    private static boolean isAboutFood(JsonObject recipe) {
        return recipe.has("output") && recipe.has("inputs") && (recipe.toString().contains(FoodType.FOOD) || recipe.toString().contains("\"slimeball\""));
    }

    @Test
    void smeltsTheSameAsInTheOriginal(MinecraftServer server) {
        List<String> different = new ArrayList<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("smelting.json", recipe -> recipe.toString().contains(FoodType.FOOD))) {
            JsonObject output = recipe.getAsJsonObject("output");
            SingleRecipeInput input = new SingleRecipeInput(new ItemStack(find(recipe.getAsJsonObject("input")).orElseThrow()));
            ItemStack result = server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, TestLevels.overworld(server))
                    .map(found -> found.value().getResultItem(server.registryAccess())).orElse(ItemStack.EMPTY);
            if (result.is(find(output).orElseThrow()) && result.getCount() == output.get("count").getAsInt()) same++;
            else different.add(input + " makes " + result + " instead of " + output);
        }
        assertEquals("", String.join("\n", different));
        assertEquals(57, same);
    }

    @Test
    void everyRecipeIsFromTheOriginal() {
        Map<ResourceLocation, String> files = new HashMap<>();
        FoodCrafting.addTo(files);
        // Two kinds of slime make a piston sticky and a lead.
        long own = files.keySet().stream().filter(file -> file.getPath().contains("/food/")).count();
        assertEquals(4 + 1 + (FoodTags.exists("foodHeavycream") ? 1 : 0), files.size() - own, "and the empty can and a cake");
        // Sauce and cream come in bottles. Ketchup is good for up to five pizzas.
        assertEquals(79 + (FoodTags.exists("foodKetchup") ? 5 : 0) + (FoodTags.exists("foodBarbecuesauce") ? 1 : 0), own);
    }
}
