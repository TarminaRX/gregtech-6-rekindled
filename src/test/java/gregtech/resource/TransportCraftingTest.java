package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTHoppers;
import gregtech.registry.GTItemPipes;
import gregtech.registry.GTPipelines;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The recipes of item pipes, hoppers, pipelines and pumps, compared with the export in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class TransportCraftingTest {
    private static final String TOOL = "craftingTool";
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Screwdriver", GTTools.SCREWDRIVER.get(),
            "Wrench", GTTools.WRENCH.get(), "HardHammer", GTTools.HARD_HAMMER.get(),
            "BendingCylinder", GTTools.BENDING_CYLINDER.get());

    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));

        Set<Item> own = new HashSet<>();
        Stream.of(GTItemPipes.pipes(), GTHoppers.hoppers(), GTPipelines.machines(), GTPipelines.pipelines().stream())
                .flatMap(blocks -> blocks).forEach(block -> own.add(block.asItem()));
        assertEquals(126 + 120 + 6 + 5, own.size());
        Set<Item> crafted = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> makesOneOf(recipe, own))) {
            Item expected = itemsFor(recipe.getAsJsonObject("output")).findFirst().orElseThrow().getItem();
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = grid(recipe, first);
                ItemStack result = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            assertTrue(crafted.add(expected), "Two recipes for " + expected);
        }
        Map<ResourceLocation, String> files = new HashMap<>();
        TransportCrafting.addTo(files);
        assertEquals(crafted.size(), files.size());
        assertEquals(own, crafted);
    }

    private static boolean makesOneOf(JsonObject recipe, Set<Item> items) {
        return recipe.has("output") && recipe.has("width") && recipe.getAsJsonObject("output").get("item").getAsString().startsWith("gregtech:")
                && itemsFor(recipe.getAsJsonObject("output")).anyMatch(stack -> items.contains(stack.getItem()));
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
