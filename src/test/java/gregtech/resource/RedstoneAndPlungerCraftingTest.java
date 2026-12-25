package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTRedstoneWires;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wires for redstone, the pressure valve and plungers, compared with the export in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class RedstoneAndPlungerCraftingTest {
    private static final String TOOL = "craftingTool";
    private static final String METATOOL = "gregtech:gt.metatool.01";
    private static final Map<Integer, MaterialToolItem> HAND_TOOLS = Map.of(44, GTTools.PLUNGER.get(), 64, GTTools.SCISSORS.get(), 66, GTTools.PINCERS.get());
    private static final Pattern DURABILITY = Pattern.compile("[{,]j:(\\d+)");
    private static final int PRESSURE_VALVE = 2000;
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Screwdriver", GTTools.SCREWDRIVER.get(), "Wrench", GTTools.WRENCH.get(),
            "WireCutter", GTTools.WIRE_CUTTER.get(), "File", GTTools.FILE.get(), "HardHammer", GTTools.HARD_HAMMER.get());

    private static Optional<List<ItemStack>> grid(JsonObject recipe) {
        List<ItemStack> grid = new ArrayList<>();
        for (JsonElement input : recipe.getAsJsonArray("inputs")) {
            if (input.isJsonNull()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            String name = input.getAsJsonObject().get("ore").getAsString();
            ItemStack stack = name.startsWith(TOOL) ? TOOLS.get(name.substring(TOOL.length())).create(ToolMaterials.of("Steel", "Steel")) : materialItem(name);
            if (stack.isEmpty()) return Optional.empty();
            grid.add(stack);
        }
        return Optional.of(grid);
    }

    /** Such as {@code plateBrass}. The name of the material begins with the last part that is one. */
    private static ItemStack materialItem(String name) {
        for (String form : List.of("plateCurved", "plateGem", "plate", "ring", "screw", "stick", "wireGt01")) {
            if (!name.startsWith(form)) continue;
            String material = name.substring(form.length()).replace("AnyRubber", "Rubber");
            if (MaterialCatalog.get().materials().stream().noneMatch(known -> known.name().equals(material))) continue;
            if (form.equals("wireGt01")) {
                return GTRedstoneWires.find(MaterialCatalog.get().form(form), MaterialCatalog.get().material(material)).orElseThrow().toStack();
            }
            return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
        }
        throw new AssertionError("What is " + name + "?");
    }

    private static ItemStack craft(MinecraftServer server, JsonObject recipe, List<ItemStack> grid) {
        boolean isShaped = recipe.has("width");
        return Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.size(), isShaped ? recipe.get("height").getAsInt() : 1,
                grid.toArray(ItemStack[]::new));
    }

    @Test
    void wiresAndValves(MinecraftServer server) {
        Set<Item> made = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", RedstoneAndPlungerCraftingTest::isWireOrValve)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Item expected = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).iterator().next();
            ItemStack result = craft(server, recipe, grid(recipe).orElseThrow());
            assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result);
            made.add(expected);
        }
        assertEquals(GTRedstoneWires.wires().count() + 1, made.size());
    }

    private static boolean isWireOrValve(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        String item = recipe.getAsJsonObject("output").get("item").getAsString();
        int meta = recipe.getAsJsonObject("output").get("meta").getAsInt();
        return item.equals(OldItems.MACHINES) && meta >= 27000 && meta < 27600 || item.equals(OldItems.TECHNOLOGICAL) && meta == PRESSURE_VALVE;
    }

    @Test
    void toolsOfEveryMaterial(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        HandToolCrafting.addTools(files);
        int made = 0;
        int waiting = 0;
        Map<Item, Integer> counts = new HashMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", RedstoneAndPlungerCraftingTest::isHandTool)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Optional<List<ItemStack>> grid = grid(recipe);
            if (grid.isEmpty()) {
                waiting++;
                continue;
            }
            ItemStack tool = craft(server, recipe, grid.get());
            assertTrue(tool.is(HAND_TOOLS.get(output.get("meta").getAsInt())), recipe + " made " + tool);
            Matcher durability = DURABILITY.matcher(output.get("nbt").getAsString());
            assertEquals(durability.find() ? Long.parseLong(durability.group(1)) : 1, ToolWear.maximum(tool), recipe.toString());
            counts.merge(tool.getItem(), 1, Integer::sum);
            made++;
        }
        Growth.checkMissing(Map.of("tools", 0), Map.of("tools", waiting));
        assertEquals(made, files.size(), "There are recipes that the original does not have: " + counts);
        assertEquals(HAND_TOOLS.size(), counts.size());
    }

    @Test
    void scissorsCutPaper(MinecraftServer server) {
        ItemStack scissors = GTTools.SCISSORS.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack none = ItemStack.EMPTY;
        assertTrue(Crafting.craft(server, 2, 2, none, new ItemStack(Items.STRING), new ItemStack(Items.PAPER), scissors).is(Items.NAME_TAG));
        assertEquals(9, Crafting.craft(server, 2, 2, scissors, none, none, new ItemStack(Items.PAPER)).getCount());
        assertTrue(scissors.is(GTTools.usableAs("scissors")));
        assertTrue(new ItemStack(GTTools.PINCERS.get()).is(GTTools.usableAs("pincers")));
    }

    private static boolean isHandTool(JsonObject recipe) {
        return recipe.has("output") && recipe.getAsJsonObject("output").get("item").getAsString().equals(METATOOL)
                && HAND_TOOLS.containsKey(recipe.getAsJsonObject("output").get("meta").getAsInt());
    }
}
