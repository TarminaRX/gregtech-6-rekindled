package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTCovers;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The recipes of all covers, compared with the export in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class CoverCraftingTest {
    private static final String TOOL = "craftingTool";
    private static final String GLUE = "itemGlue";
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Screwdriver", GTTools.SCREWDRIVER.get(),
            "Wrench", GTTools.WRENCH.get(), "HardHammer", GTTools.HARD_HAMMER.get());

    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        List<Integer> covers = GTTechnology.entries().stream().map(GTTechnology.Entry::id).filter(id -> id >= 1000 && id < 1100).toList();
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));

        int recipes = 0;
        int waiting = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> isCover(recipe, covers))) {
            Item expected = GTTechnology.get(recipe.getAsJsonObject("output").get("meta").getAsInt()).get();
            // One of them waits for glue.
            if (groups.getOrDefault(GLUE, List.of()).isEmpty() && recipe.toString().contains('"' + GLUE + '"')) {
                waiting++;
                continue;
            }
            boolean isShaped = recipe.has("width");
            int width = isShaped ? recipe.get("width").getAsInt() : recipe.getAsJsonArray("inputs").size();
            int height = isShaped ? recipe.get("height").getAsInt() : 1;
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = grid(recipe, first);
                ItemStack result = Crafting.craft(server, width, height, grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            recipes++;
        }
        Map<ResourceLocation, String> files = new HashMap<>();
        CoverCrafting.addTo(files);
        assertEquals(recipes, files.size());
        assertTrue(recipes + waiting >= covers.size(), "Every cover can be made");
        covers.forEach(cover -> assertNotNull(GTCovers.find(GTTechnology.get(cover).toStack())));
    }

    private static boolean isCover(JsonObject recipe, List<Integer> covers) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        return output.get("item").getAsString().equals(OldItems.TECHNOLOGICAL) && covers.contains(output.get("meta").getAsInt());
    }

    /** The first or the last thing that fits into each slot. */
    private List<ItemStack> grid(JsonObject recipe, boolean first) {
        List<ItemStack> grid = new ArrayList<>();
        for (JsonElement input : recipe.getAsJsonArray("inputs")) {
            List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
            assertFalse(choices.isEmpty(), "Nothing for " + input);
            grid.add(first ? choices.getFirst() : choices.getLast());
        }
        return grid;
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        if (name.startsWith(TOOL)) return List.of(TOOLS.get(name.substring(TOOL.length())).create(ToolMaterials.of("Steel", "Wood")));
        return groups.getOrDefault(name, List.of());
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }
}
