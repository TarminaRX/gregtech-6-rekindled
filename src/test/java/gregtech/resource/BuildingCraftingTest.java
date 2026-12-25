package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** Crafts everything that the original makes of concrete, asphalt, foam and glass, and all rails, panels, scaffolds, ropes and empty cans. */
@ExtendWith(EphemeralTestServerProvider.class)
class BuildingCraftingTest {
    private static final Map<String, MaterialToolItem> TOOLS = Map.of(
            "craftingToolSaw", GTTools.SAW.get(), "craftingToolScrewdriver", GTTools.SCREWDRIVER.get(), "craftingToolDrill", GTTools.HAND_DRILL.get(),
            "craftingToolScissors", GTTools.SCISSORS.get(), "craftingToolBlade", GTTools.KNIFE.get(), "craftingToolWireCutter", GTTools.WIRE_CUTTER.get(),
            "craftingToolFile", GTTools.FILE.get());
    private static final String MACHINES = "gregtech:gt.multitileentity";
    /** Every item of a name in the original's dictionary that exists here. */
    private final Map<String, List<ItemStack>> dictionary = readDictionary();

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", BuildingCraftingTest::makesBuildingBlocks)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Set<Item> expected = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt());
            List<ItemStack[]> grids = grids(recipe);
            if (expected.isEmpty() || grids.isEmpty()) {
                missing.merge(output.get("item").getAsString() + ":" + output.get("meta"), 1, Integer::sum);
                continue;
            }
            ItemStack wanted = new ItemStack(expected.iterator().next(), output.get("count").getAsInt());
            boolean isSame = true;
            for (ItemStack[] grid : grids) {
                ItemStack result = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid);
                if (ItemStack.matches(wanted, result)) continue;
                isSame = false;
                different.add(wanted + " was " + result + " of " + List.of(grid));
            }
            if (isSame) same++;
        }
        assertEquals(List.of(), different.subList(0, Math.min(20, different.size())), different.size() + " differ");
        // Ropes of grass need dried grass. Those of hemp have no recipe without a plant of other mods.
        Growth.check(Map.of(MACHINES + ":32013", 1), missing, 224 + 16 + 48 + 30 + 15 + 60 + 4 + 1, same);
    }

    /** Whatever is not in the export must not be craftable either. */
    @Test
    void nothingElseMakesThem(MinecraftServer server) {
        Map<Item, Integer> expected = new HashMap<>();
        ReferenceRecipes.readMatching("crafting.json.gz", BuildingCraftingTest::makesBuildingBlocks).forEach(recipe -> {
            JsonObject output = recipe.getAsJsonObject("output");
            OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).forEach(item -> expected.merge(item, 1, Integer::sum));
        });
        Map<Item, Integer> actual = new HashMap<>();
        server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream().filter(holder -> !holder.value().isSpecial()).forEach(holder -> {
            Item result = holder.value().getResultItem(server.registryAccess()).getItem();
            if (expected.containsKey(result)) actual.merge(result, 1, Integer::sum);
        });
        Item grassRope = BuiltInRegistries.ITEM.get(GregTech.id("rope/grass"));
        if (!actual.containsKey(grassRope)) expected.remove(grassRope);
        assertEquals(expected, actual);
        assertEquals(12, actual.get(Items.ACTIVATOR_RAIL));
    }

    private static boolean makesBuildingBlocks(JsonObject recipe) {
        if (!recipe.has("output") || recipe.get("output").isJsonNull() || !recipe.has("width")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        String item = output.get("item").getAsString();
        int meta = output.get("meta").getAsInt();
        if (item.equals("gregtech:gt.multiitem.randomtools")) return meta == 999;
        if (item.equals(MACHINES)) return meta >= 8400 && meta < 8460 || meta >= 32_452 && meta < 32_500 || Set.of(32_011, 32_012, 32_013, 32_014, 32_108, 32_112).contains(meta);
        return item.matches("minecraft:(golden_|detector_|activator_)?rail|gregtech:gt\\.block\\.(cfoam|concrete|asphalt|glass|rail).*");
    }

    /** One grid for every kind of an ingredient, so that no kind is forgotten. */
    private List<ItemStack[]> grids(JsonObject recipe) {
        List<List<ItemStack>> places = new ArrayList<>();
        int most = 1;
        for (JsonElement input : recipe.getAsJsonArray("inputs")) {
            List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
            if (choices.isEmpty()) return List.of();
            most = Math.max(most, choices.size());
            places.add(choices);
        }
        List<ItemStack[]> grids = new ArrayList<>();
        for (int i = 0; i < most; i++) {
            int number = i;
            grids.add(places.stream().map(choices -> choices.get(number % choices.size()).copy()).toArray(ItemStack[]::new));
        }
        return grids;
    }

    private List<ItemStack> choices(JsonObject stack) {
        if (!stack.has("ore")) return OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).stream().map(ItemStack::new).toList();
        String name = stack.get("ore").getAsString();
        MaterialToolItem tool = TOOLS.get(name);
        return tool != null ? List.of(tool.create(ToolMaterials.of("Steel", "Wood"))) : dictionary.getOrDefault(name, List.of());
    }

    private static Map<String, List<ItemStack>> readDictionary() {
        Map<String, List<ItemStack>> dictionary = new HashMap<>();
        for (JsonElement entry : ReferenceRecipes.read("oredict.json.gz").getAsJsonArray()) {
            JsonArray items = entry.getAsJsonObject().getAsJsonArray("items");
            List<ItemStack> found = items.asList().stream().map(JsonElement::getAsJsonObject).flatMap(BuildingCraftingTest::find).toList();
            dictionary.put(entry.getAsJsonObject().get("name").getAsString(), found);
        }
        return dictionary;
    }

    private static Stream<ItemStack> find(JsonObject stack) {
        Set<Item> items = OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt());
        if (!items.isEmpty()) return items.stream().map(ItemStack::new);
        if (!stack.has("prefix")) return Stream.empty();
        return MaterialCatalog.get().materials().stream().filter(material -> material.name().equals(stack.get("material").getAsString()))
                .map(material -> MaterialItemLookup.stack(stack.get("prefix").getAsString(), material, 1)).filter(part -> !part.isEmpty());
    }
}
