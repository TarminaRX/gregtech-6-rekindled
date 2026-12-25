package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts everything that the original makes of our own wood and of resin. */
@ExtendWith(EphemeralTestServerProvider.class)
class TreeCraftingTest {
    private static final Map<String, MaterialToolItem> TOOLS = Map.of(
            "craftingToolSaw", GTTools.SAW.get(), "craftingToolSawAxe", GTTools.AXE.get(), "craftingToolFile", GTTools.FILE.get(),
            "craftingToolKnife", GTTools.KNIFE.get(), "craftingToolSoftHammer", GTTools.SOFT_HAMMER.get(),
            "craftingToolHandDrill", GTTools.HAND_DRILL.get(), "craftingToolScrewdriver", GTTools.SCREWDRIVER.get());
    private static final Set<String> RESIN = Set.of("itemResin", "craftingPistonGlue");

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        Set<Item> own = GTTrees.byOriginalId().values().stream().flatMap(items -> items.values().stream()).collect(Collectors.toSet());
        own.add(GTTrees.SAP_BAG.asItem());
        int same = 0;
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", candidate -> isAbout(candidate, own))) {
            JsonObject output = recipe.getAsJsonObject("output");
            Optional<ItemStack> expected = find(output);
            if (expected.isEmpty()) {
                int number = output.get("meta").getAsInt();
                missing.merge(output.get("item").getAsString() + ":" + (number < 7000 ? number : number / 1000 + "xxx"), 1, Integer::sum);
                continue;
            }
            ItemStack result = craft(server, recipe);
            boolean matches = expected.get().getItem() instanceof MaterialToolItem
                    ? result.is(expected.get().getItem())
                    : ItemStack.matches(expected.get().copyWithCount(output.get("count").getAsInt()), result);
            if (matches) same++;
            else different.add(expected.get() + " was " + result);
        }
        // Clubs do not exist yet.
        Growth.checkMissing(Map.of("gregtech:gt.metatool.01:24", 27), missing);
        // Two planks above each other give the sticks of vanilla, see docs/PARITY.md.
        assertEquals(GTTrees.all().size(), different.size(), different.toString());
        assertTrue(different.stream().allMatch(difference -> difference.matches("1 gregtech:stick/\\w+ was 4 minecraft:stick")), different.toString());

        // The other way round: nothing that the original does not have.
        Map<ResourceLocation, String> files = new HashMap<>();
        TreeData.addTo(files);
        long recipes = files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count();
        int notInTheTreeData = 3 + 3 * GTTrees.all().size(); // Torches, sticky pistons, the bag, panels, bookshelves and crates for bottles.
        assertEquals(recipes, same - notInTheTreeData);
    }

    @Test
    void saplingsHaveAStickInThem(MinecraftServer server) {
        for (MaterialToolItem tool : List.of(GTTools.SAW.get(), GTTools.KNIFE.get())) {
            for (Item sapling : List.of(Items.OAK_SAPLING, GTTrees.all().iterator().next().sapling().asItem())) {
                ItemStack stick = Crafting.craft(server, 1, 2, tool.create(ToolMaterials.of("Steel", "Wood")), new ItemStack(sapling));
                assertEquals("1 minecraft:stick", stick.toString());
            }
        }
    }

    private static boolean isAbout(JsonObject recipe, Set<Item> own) {
        if (!recipe.has("output") || recipe.get("output").isJsonNull()) return false;
        return Stream.concat(Stream.of(recipe.get("output")), ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")))
                .filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject)
                .anyMatch(stack -> stack.has("ore") ? RESIN.contains(stack.get("ore").getAsString()) : find(stack).filter(item -> own.contains(item.getItem())).isPresent());
    }

    private static ItemStack craft(MinecraftServer server, JsonObject recipe) {
        JsonArray inputs = recipe.getAsJsonArray("inputs");
        boolean shaped = recipe.get("type").getAsString().equals("shaped");
        int width = shaped ? recipe.get("width").getAsInt() : Math.min(3, inputs.size());
        int height = shaped ? recipe.get("height").getAsInt() : Math.ceilDiv(inputs.size(), width);
        ItemStack[] grid = new ItemStack[width * height];
        for (int i = 0; i < grid.length; i++) {
            grid[i] = i >= inputs.size() || inputs.get(i).isJsonNull() ? ItemStack.EMPTY : ingredient(inputs.get(i).getAsJsonObject());
        }
        return Crafting.craft(server, width, height, grid);
    }

    private static ItemStack ingredient(JsonObject stack) {
        if (!stack.has("ore")) return find(stack).orElseThrow().copyWithCount(1);
        String name = stack.get("ore").getAsString();
        if (RESIN.contains(name)) return GTTrees.RUBBER_RESIN.toStack();
        if (name.equals("screwAnyIronOrSteel")) return MaterialItemLookup.stack("screw", MaterialCatalog.get().material("Steel"), 1);
        if (name.equals("itemGlue")) return GTWoods.GLUE_BOTTLE.toStack();
        if (name.equals("boltAnyWood")) return MaterialItemLookup.stack("bolt", MaterialCatalog.get().material("Wood"), 1);
        if (name.equals("craftingLeather")) return new ItemStack(Items.LEATHER);
        if (name.equals("stickAnyWood")) return new ItemStack(Items.STICK);
        MaterialToolItem tool = TOOLS.get(name);
        if (tool != null) return tool.create(ToolMaterials.of("Steel", "Wood"));
        MaterialForm form = MaterialCatalog.get().forms().stream().filter(candidate -> name.startsWith(candidate.name()))
                .max(Comparator.comparing(candidate -> candidate.name().length())).orElseThrow(() -> new AssertionError(name));
        return MaterialItemLookup.stack(form.name(), MaterialCatalog.get().material(name.substring(form.name().length())), 1);
    }

    private static Optional<ItemStack> find(JsonObject stack) {
        String item = stack.get("item").getAsString();
        if (item.equals("gregtech:gt.metatool.01")) {
            return stack.get("meta").getAsInt() == 46 ? Optional.of(GTTools.ROLLING_PIN.toStack()) : Optional.empty();
        }
        Set<Item> found = OldItems.find(item, stack.get("meta").getAsInt());
        if (!found.isEmpty()) return Optional.of(new ItemStack(found.iterator().next()));
        if (!stack.has("prefix")) return Optional.empty();
        ItemStack part = MaterialItemLookup.stack(stack.get("prefix").getAsString(), MaterialCatalog.get().material(stack.get("material").getAsString()), 1);
        return part.isEmpty() ? Optional.empty() : Optional.of(part);
    }
}
