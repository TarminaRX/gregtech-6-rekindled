package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.tool.MaterialToolItem;
import gregtech.block.tree.TreeTypes;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBottles;
import gregtech.registry.GTTools;
import gregtech.registry.GTTrees;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts everything that the original makes of any wood, as planks, beams, logs, slabs, buttons or with glue. */
@ExtendWith(EphemeralTestServerProvider.class)
class WoodCraftingTest {
    private static final Map<String, MaterialToolItem> TOOLS = Map.ofEntries(
            Map.entry("craftingToolSaw", GTTools.SAW.get()), Map.entry("craftingToolSawAxe", GTTools.AXE.get()),
            Map.entry("craftingToolFile", GTTools.FILE.get()), Map.entry("craftingToolKnife", GTTools.KNIFE.get()),
            Map.entry("craftingToolSoftHammer", GTTools.SOFT_HAMMER.get()), Map.entry("craftingToolHardHammer", GTTools.HARD_HAMMER.get()),
            Map.entry("craftingToolHandDrill", GTTools.HAND_DRILL.get()), Map.entry("craftingToolScrewdriver", GTTools.SCREWDRIVER.get()),
            Map.entry("craftingToolWrench", GTTools.WRENCH.get()));
    private static final int ROLLING_PIN = 46;
    private static final Set<String> VANILLA_WOOD = Set.of("minecraft:log", "minecraft:log2", "minecraft:planks", "minecraft:wooden_slab",
            "minecraft:oak_stairs", "minecraft:spruce_stairs", "minecraft:birch_stairs", "minecraft:jungle_stairs", "minecraft:acacia_stairs", "minecraft:dark_oak_stairs");
    /** The names in the OreDictionary that stand for wood or glue. */
    private static final Set<String> WOODEN = Set.of("plankWood", "plankAnyWood", "slabWood", "beamWood", "buttonWood", "itemGlue", "plankRainbowood",
            "plateWood", "plateWoodTreated", "plateRainbowood");

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        Map<String, Integer> same = new TreeMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        Map<String, Integer> knownDifferences = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", WoodCraftingTest::isAboutWood)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Optional<ItemStack> expected = find(output);
            Optional<ItemStack[]> grid = grid(recipe);
            if (expected.isEmpty() || grid.isEmpty()) {
                missing.merge(output.get("item").getAsString() + (output.get("item").getAsString().equals("gregtech:gt.metatool.01") ? ":" + output.get("meta") : ""), 1, Integer::sum);
                continue;
            }
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            boolean isShaped = recipe.get("type").getAsString().equals("shaped");
            int width = isShaped ? recipe.get("width").getAsInt() : Math.min(3, inputs.size());
            ItemStack result = Crafting.craft(server, width, isShaped ? recipe.get("height").getAsInt() : Math.ceilDiv(inputs.size(), width), grid.get());
            boolean matches = expected.get().getItem() instanceof MaterialToolItem ? result.is(expected.get().getItem())
                    : ItemStack.matches(expected.get().copyWithCount(output.get("count").getAsInt()), result);
            if (matches) same.merge(kindOf(result), 1, Integer::sum);
            else if (!knownDifference(output, result).isEmpty()) knownDifferences.merge(knownDifference(output, result), 1, Integer::sum);
            else different.add(output.get("item").getAsString() + ":" + output.get("meta") + " x" + output.get("count") + " was " + result + " of " + recipe.get("inputs").toString().replaceAll("\\{\"(item|ore)\":|gregtech:gt.|craftingTool|\"|\\}", ""));
        }
        assertEquals(List.of(), different.subList(0, Math.min(70, different.size())), different.size() + " differ, " + same + ", missing " + missing);
        // Bookshelves, crates for bottles, clubs and the like belong to others. New items bring new recipes.
        Growth.atLeast(1362, same.values().stream().mapToInt(Integer::intValue).sum(), "recipes with wood, " + same + ", waiting: " + missing);
        assertEquals(Map.of("sticks", 36, "tiny plates", 1, "slab of stairs", 1, "daylight detector", 1, "vanilla gives more doors today", 1), knownDifferences);
    }

    /** See docs/PARITY.md, and the comments of the classes that make the recipes. */
    private static String knownDifference(JsonObject output, ItemStack result) {
        if (result.is(Items.STICK) && result.getCount() == 4) return "sticks";
        if (result.is(Items.OAK_DOOR)) return "vanilla gives more doors today";
        // The generic rule for plates gives nine.
        if (result.toString().equals("9 gregtech:plate_tiny/rainbowood")) return "tiny plates";
        // In the original both slabs have this recipe, too, and only the first one counts.
        if (result.is(Items.OAK_SLAB) && output.get("item").getAsString().endsWith("planks.slab.0")) return "slab of stairs";
        // Vanilla takes blocks of glass, and has done so for longer than this mod exists.
        if (output.get("item").getAsString().equals("minecraft:daylight_detector")) return "daylight detector";
        return "";
    }

    private static String kindOf(ItemStack stack) {
        return stack.getItemHolder().unwrapKey().orElseThrow().location().getPath().replaceAll("/.*", "");
    }

    private static boolean isAboutWood(JsonObject recipe) {
        if (!recipe.has("output") || recipe.get("output").isJsonNull()) return false;
        return Stream.concat(Stream.of(recipe.get("output")), ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")))
                .filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject)
                .anyMatch(stack -> stack.has("ore") ? WOODEN.contains(stack.get("ore").getAsString()) : isWood(stack));
    }

    private static boolean isWood(JsonObject stack) {
        String item = stack.get("item").getAsString();
        return VANILLA_WOOD.contains(item) || item.matches("gregtech:gt\\.block\\.(log|beam|planks).*");
    }

    private static Optional<ItemStack[]> grid(JsonObject recipe) {
        JsonArray inputs = recipe.getAsJsonArray("inputs");
        boolean isShaped = recipe.get("type").getAsString().equals("shaped");
        int width = isShaped ? recipe.get("width").getAsInt() : Math.min(3, inputs.size());
        int height = isShaped ? recipe.get("height").getAsInt() : Math.ceilDiv(inputs.size(), width);
        ItemStack[] grid = new ItemStack[width * height];
        for (int i = 0; i < grid.length; i++) {
            if (i >= inputs.size() || inputs.get(i).isJsonNull()) {
                grid[i] = ItemStack.EMPTY;
                continue;
            }
            grid[i] = ingredient(inputs.get(i).getAsJsonObject());
            if (grid[i].isEmpty()) return Optional.empty();
        }
        return Optional.of(grid);
    }

    private static ItemStack ingredient(JsonObject stack) {
        if (!stack.has("ore")) return find(stack).orElse(ItemStack.EMPTY).copyWithCount(1);
        String name = stack.get("ore").getAsString();
        MaterialToolItem tool = TOOLS.get(name);
        if (tool != null) return tool.create(ToolMaterials.of("Steel", "Wood"));
        return switch (name) {
            case "stickAnyWood", "stickWood" -> new ItemStack(Items.STICK);
            case "plankWood", "plankAnyWood" -> GTTrees.get(TreeTypes.MAPLE).planks().toStack();
            case "slabWood" -> GTTrees.get(TreeTypes.MAPLE).slab().toStack();
            case "beamWood" -> GTWoods.deadLogs().getFirst().block().toStack();
            case "buttonWood" -> new ItemStack(Items.OAK_BUTTON);
            case "itemGlue" -> GTWoods.GLUE_BOTTLE.toStack();
            case "itemString" -> new ItemStack(Items.STRING);
            case "paperEmpty" -> new ItemStack(Items.PAPER);
            case "itemLubricantEarly" -> GTBottles.byFluid().get("seedoil").toStack();
            case "itemRedstone" -> new ItemStack(Items.REDSTONE);
            case "gemDiamond" -> new ItemStack(Items.DIAMOND);
            case "ingotIron", "craftingPistonIngot" -> new ItemStack(Items.IRON_INGOT);
            case "stoneCobble" -> new ItemStack(Items.COBBLESTONE);
            case "craftingQuartz" -> new ItemStack(Items.QUARTZ);
            case "plankRainbowood", "plateRainbowood" -> planks(7);
            case "plateWood" -> planks(9);
            case "plateWoodTreated" -> planks(10);
            default -> material(name);
        };
    }

    private static ItemStack planks(int kind) {
        return new ItemStack(OldItems.find("gregtech:gt.block.planks", kind).iterator().next());
    }

    private static ItemStack material(String name) {
        MaterialForm form = MaterialCatalog.get().forms().stream().filter(candidate -> name.startsWith(candidate.name()))
                .max(Comparator.comparing(candidate -> candidate.name().length())).orElse(null);
        if (form == null) return ItemStack.EMPTY;
        String material = switch (name.substring(form.name().length())) {
            case "AnyIronOrSteel" -> "WroughtIron";
            case "AnyWoodOrPlastic" -> "Plastic";
            case "AnyWood" -> "Wood";
            case "AnyCopper" -> "Copper";
            default -> name.substring(form.name().length());
        };
        return MaterialCatalog.get().materials().stream().filter(candidate -> candidate.name().equals(material)).findFirst()
                .map(found -> MaterialItemLookup.stack(form.name(), found, 1)).orElse(ItemStack.EMPTY);
    }

    private static Optional<ItemStack> find(JsonObject stack) {
        String item = stack.get("item").getAsString();
        int meta = stack.get("meta").getAsInt();
        if (item.equals("gregtech:gt.metatool.01")) return meta == ROLLING_PIN ? Optional.of(GTTools.ROLLING_PIN.toStack()) : Optional.empty();
        Set<Item> found = OldItems.find(item, meta);
        if (!found.isEmpty()) return Optional.of(new ItemStack(found.iterator().next()));
        if (!stack.has("prefix")) return Optional.empty();
        ItemStack part = MaterialItemLookup.stack(stack.get("prefix").getAsString(), MaterialCatalog.get().material(stack.get("material").getAsString()), 1);
        return part.isEmpty() ? Optional.empty() : Optional.of(part);
    }
}
