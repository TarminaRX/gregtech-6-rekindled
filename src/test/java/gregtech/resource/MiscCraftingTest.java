package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Crafts all suits, spikes, bars, small portals, the lantern and the magic field absorber as the original does, and nothing else makes them. */
@ExtendWith(EphemeralTestServerProvider.class)
class MiscCraftingTest {
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Scissors", GTTools.SCISSORS.get(), "MagnifyingGlass", GTTools.MAGNIFYING_GLASS.get(),
            "WireCutter", GTTools.WIRE_CUTTER.get(), "Saw", GTTools.SAW.get(), "HardHammer", GTTools.HARD_HAMMER.get(), "SoftHammer", GTTools.SOFT_HAMMER.get(),
            "Wrench", GTTools.WRENCH.get());
    private static final String TOOL = "craftingTool";
    private static final Set<Integer> MACHINES = Set.of(10_180, 32_000, 32_758, 32_766);

    private final Map<String, List<ItemStack>> dictionary = new HashMap<>();

    private static boolean isOurs(JsonObject recipe) {
        if (!recipe.has("output") || recipe.get("output").isJsonNull() || !recipe.has("inputs")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        String item = output.get("item").getAsString();
        return item.matches("gregtech:gt\\.(armor\\.hazmat|block\\.spikes|block\\.bars)\\..*") || item.equals(OldItems.MACHINES) && MACHINES.contains(output.get("meta").getAsInt());
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> dictionary.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> find(item.getAsJsonObject())).toList()));
        Map<Item, Integer> expected = new HashMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", MiscCraftingTest::isOurs)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Item wanted = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).iterator().next();
            List<List<ItemStack>> places = places(recipe.getAsJsonArray("inputs"));
            if (places.stream().anyMatch(List::isEmpty)) {
                missing.merge(wanted.toString(), 1, Integer::sum);
                continue;
            }
            expected.merge(wanted, 1, Integer::sum);
            int kinds = places.stream().mapToInt(List::size).max().orElseThrow();
            boolean isShaped = recipe.has("width") && !recipe.get("width").isJsonNull();
            boolean isSame = true;
            for (int kind = 0; kind < kinds; kind++) {
                int number = kind;
                ItemStack[] grid = places.stream().map(choices -> choices.get(number % choices.size()).copy()).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.length, isShaped ? recipe.get("height").getAsInt() : 1, grid);
                if (result.is(wanted) && result.getCount() == output.get("count").getAsInt()) continue;
                isSame = false;
                different.add(wanted + " was " + result + " of " + List.of(grid));
            }
            if (isSame) same++;
        }
        assertEquals(List.of(), different.subList(0, Math.min(10, different.size())), different.size() + " differ");
        // 24 pieces of suits, 40 recipes of spikes, 6 of bars and 4 blocks.
        Growth.check(Map.of(), missing, 24 + 40 + 6 + 4, same);

        Map<Item, Integer> actual = new HashMap<>();
        server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream().filter(holder -> !holder.value().isSpecial()).forEach(holder -> {
            Item result = holder.value().getResultItem(server.registryAccess()).getItem();
            if (expected.containsKey(result)) actual.merge(result, 1, Integer::sum);
        });
        assertEquals(expected, actual);
    }

    private List<List<ItemStack>> places(JsonArray inputs) {
        List<List<ItemStack>> places = new ArrayList<>();
        for (JsonElement input : inputs) places.add(input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject()));
        return places;
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return find(input).toList();
        String name = input.get("ore").getAsString();
        if (!name.startsWith(TOOL)) return dictionary.getOrDefault(name, List.of());
        MaterialToolItem tool = TOOLS.get(name.substring(TOOL.length()));
        if (name.endsWith("SawAxe")) return dictionary.getOrDefault(name, List.of()).isEmpty() ? List.of(GTTools.SAW.get().create(ToolMaterials.of("Steel", "Wood"))) : dictionary.get(name);
        if (name.endsWith("Blade") || name.endsWith("Knife")) tool = GTTools.KNIFE.get();
        return tool == null ? List.of() : List.of(tool.create(ToolMaterials.of(name.endsWith("Glass") ? "Glass" : "Steel", "Wood")));
    }

    private static Stream<ItemStack> find(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1)).filter(stack -> !stack.isEmpty());
    }
}
