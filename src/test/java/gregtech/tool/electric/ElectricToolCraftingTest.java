package gregtech.tool.electric;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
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
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Builds every electric tool, head and branch cutter of the export, and looks for some that it does not have. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricToolCraftingTest {
    private static final String METATOOL = "gregtech:gt.metatool.01";
    private static final int BRANCH_CUTTER = 30;
    private static final Set<String> HEADS = Set.of("toolHeadDrill", "toolHeadChainsaw", "toolHeadWrench");
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("craftingToolScrewdriver", GTTools.SCREWDRIVER.get(),
            "craftingToolFile", GTTools.FILE.get(), "craftingToolHardHammer", GTTools.HARD_HAMMER.get());
    private static final Map<Integer, ElectricToolItem> ELECTRIC = GTElectricTools.electric()
            .collect(Collectors.toMap(tool -> tool.get().type().originalId(), tool -> tool.get()));

    @Test
    void electricToolsAreLikeThoseOfTheOriginal(MinecraftServer server) {
        Map<String, Integer> waiting = new HashMap<>();
        Map<Item, Set<Material>> made = new HashMap<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> isTool(recipe, 100, 190))) {
            Optional<ItemStack[]> grid = grid(recipe);
            if (grid.isEmpty()) {
                waiting.merge("tools", 1, Integer::sum);
                continue;
            }
            JsonObject output = recipe.getAsJsonObject("output");
            String data = output.get("nbt").getAsString();
            ItemStack tool = Crafting.craft(server, 3, 3, grid.get());
            assertEquals(ELECTRIC.get(output.get("meta").getAsInt()), tool.getItem(), recipe.toString());
            assertEquals(new ToolPower(number(data, "f"), number(data, "g")), tool.get(GTElectricTools.POWER));
            assertEquals(Math.max(1, number(data, "j")), ToolWear.maximum(tool), recipe.toString());
            ToolMaterials materials = tool.get(GTDataComponents.TOOL_MATERIALS);
            assertEquals(number(data, "c"), materials.handle().id());
            assertEquals(number(data, "a"), Math.max(0, materials.head().id()), recipe.toString());
            made.computeIfAbsent(tool.getItem(), item -> new HashSet<>()).add(materials.head());
            same++;
        }
        assertEquals(15, made.size());
        Growth.check(Map.of("tools", 0), waiting.isEmpty() ? Map.of("tools", 0) : waiting, 15 * 1420, same);

        // The other way round, with every material there is.
        ItemStack battery = item(OldItems.MACHINES, 14001);
        ItemStack motor = item(OldItems.TECHNOLOGICAL, 12001);
        ItemStack plate = part("plateCurved", "SteelGalvanized");
        for (Material material : MaterialCatalog.get().materials()) {
            ItemStack head = MaterialItemLookup.stack("toolHeadDrill", material, 1);
            ItemStack screw = MaterialItemLookup.stack("screw", material, 1);
            if (material.isReplaced() || head.isEmpty() || screw.isEmpty()) continue;
            boolean works = !Crafting.craft(server, 3, 3, hand(GTTools.SCREWDRIVER.get()), head, screw, plate, motor, plate, plate, battery, plate).isEmpty();
            assertEquals(made.get(GTElectricTools.get("mining_drill_lv")).contains(material), works, material.name());
        }
    }

    @Test
    void headsAndBranchCuttersAreLikeThoseOfTheOriginal(MinecraftServer server) {
        Map<String, Integer> made = new HashMap<>();
        int waiting = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> isTool(recipe, BRANCH_CUTTER, BRANCH_CUTTER)
                || recipe.has("output") && recipe.getAsJsonObject("output").has("prefix") && HEADS.contains(recipe.getAsJsonObject("output").get("prefix").getAsString()))) {
            Optional<ItemStack[]> grid = grid(recipe);
            if (grid.isEmpty()) {
                waiting++;
                continue;
            }
            JsonObject output = recipe.getAsJsonObject("output");
            ItemStack result = Crafting.craft(server, 3, 3, grid.get());
            if (output.has("prefix")) {
                assertTrue(ItemStack.matches(part(output.get("prefix").getAsString(), output.get("material").getAsString()), result), recipe + " made " + result);
            } else {
                assertTrue(result.is(GTElectricTools.BRANCH_CUTTER.get()), recipe + " made " + result);
                assertEquals(Math.max(1, number(output.get("nbt").getAsString(), "j")), ToolWear.maximum(result));
            }
            made.merge(BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().replaceAll("/.*", ""), 1, Integer::sum);
        }
        Growth.checkMissing(Map.of("heads", 0), Map.of("heads", waiting));
        // Nothing beyond what the original has.
        Map<String, Integer> generated = new HashMap<>();
        server.getRecipeManager().getRecipes().forEach(recipe -> {
            String kind = recipe.id().getPath().replaceAll("/.*", "");
            if (recipe.id().getNamespace().equals("gregtech") && made.containsKey(kind)) generated.merge(kind, 1, Integer::sum);
        });
        assertEquals(made, generated);
    }

    @Test
    void theBatteryBringsItsChargeAlong(MinecraftServer server) {
        ItemStack battery = item(OldItems.MACHINES, 14011);
        battery.set(GTDataComponents.STORED_ENERGY, 1234L);
        ItemStack tool = drill(server, battery);
        assertEquals(1234, GTElectricTools.get("mining_drill_lv").stored(tool));
        assertTrue(GTElectricTools.get("mining_drill_lv").isUsable(tool));
        // What it is made of is known, but the power is only there once.
        ItemContainerContents components = tool.get(GTElectricTools.COMPONENTS);
        assertEquals(8, components.nonEmptyStream().count());
        assertTrue(components.nonEmptyStream().noneMatch(part -> part.has(GTDataComponents.STORED_ENERGY)));
        assertTrue(components.nonEmptyStream().anyMatch(part -> part.is(battery.getItem())));

        assertFalse(GTElectricTools.get("mining_drill_lv").isUsable(drill(server, item(OldItems.MACHINES, 14011))));
    }

    private static ItemStack drill(MinecraftServer server, ItemStack battery) {
        ItemStack plate = part("plateCurved", "SteelGalvanized");
        return Crafting.craft(server, 3, 3, hand(GTTools.SCREWDRIVER.get()), part("toolHeadDrill", "Steel"), part("screw", "Steel"),
                plate, item(OldItems.TECHNOLOGICAL, 12001), plate, plate, battery, plate);
    }

    @Test
    void recipesTakeThemForHandToolsAndDrainThem(MinecraftServer server) {
        Map<String, String> tags = Map.ofEntries(Map.entry("mining_drill_hv", "mining_drill"), Map.entry("chainsaw_mv", "saw"), Map.entry("buzzsaw_lv", "saw"),
                Map.entry("wrench_lv", "monkey_wrench"), Map.entry("monkey_wrench_hv", "wrench"), Map.entry("jack_hammer_hv", "jack_hammer"),
                Map.entry("screwdriver_lv", "screwdriver"), Map.entry("hand_drill_lv", "hand_drill"), Map.entry("mixer_lv", "mixer"), Map.entry("trimmer_lv", "branch_cutter"));
        tags.forEach((tool, tag) -> assertTrue(new ItemStack(GTElectricTools.get(tool)).is(GTTools.usableAs(tag)), tool));
        assertTrue(new ItemStack(GTElectricTools.get("hand_drill_lv")).is(GTTools.usableAs("drill")));
        assertTrue(new ItemStack(GTElectricTools.get("wrench_mv")).is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"))));

        // Sawing a rod into bolts.
        ElectricToolItem saw = GTElectricTools.get("buzzsaw_lv");
        ItemStack charged = saw.create(ToolMaterials.of("Steel", "Orange"), 1000, 150);
        ItemStack[] grid = {charged, ItemStack.EMPTY, ItemStack.EMPTY, part("stick", "Bronze")};
        assertTrue(ItemStack.matches(part("bolt", "Bronze").copyWithCount(2), Crafting.craft(server, 2, 2, grid)));
        ItemStack once = left(server, grid);
        assertEquals(50, saw.stored(once));
        // Less than a whole use is enough for another one, and then it is empty.
        grid[0] = once;
        assertFalse(Crafting.craft(server, 2, 2, grid).isEmpty());
        ItemStack empty = left(server, grid);
        assertTrue(empty.is(saw));
        assertEquals(0, saw.stored(empty));
        grid[0] = empty;
        assertTrue(Crafting.craft(server, 2, 2, grid).isEmpty());
        assertFalse(empty.hasCraftingRemainingItem());
    }

    private static ItemStack left(MinecraftServer server, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(2, 2, List.of(grid));
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, server.overworld()).orElseThrow().value().getRemainingItems(input).getFirst();
    }

    private static boolean isTool(JsonObject recipe, int first, int last) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        int meta = output.get("meta").getAsInt();
        return output.get("item").getAsString().equals(METATOOL) && meta >= first && meta <= last;
    }

    private static Optional<ItemStack[]> grid(JsonObject recipe) {
        List<ItemStack> grid = new ArrayList<>();
        for (JsonElement element : recipe.getAsJsonArray("inputs")) {
            if (element.isJsonNull()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            JsonObject input = element.getAsJsonObject();
            ItemStack stack = input.has("ore") ? ore(input.get("ore").getAsString()) : item(input.get("item").getAsString(), input.get("meta").getAsInt());
            if (stack.isEmpty()) return Optional.empty();
            grid.add(stack);
        }
        return Optional.of(grid.toArray(ItemStack[]::new));
    }

    private static ItemStack ore(String name) {
        if (TOOLS.containsKey(name)) return hand(TOOLS.get(name));
        for (String form : List.of("toolHeadScrewdriver", "toolHeadChainsaw", "toolHeadBuzzSaw", "toolHeadWrench", "toolHeadDrill", "toolHeadSword",
                "plateCurved", "plateGem", "plate", "stickLong", "stick", "spring", "screw", "chain", "ring")) {
            if (name.startsWith(form)) return part(form, name.substring(form.length()).replace("AnyIronSteel", "Steel"));
        }
        throw new AssertionError("What is " + name + "?");
    }

    private static ItemStack part(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static ItemStack item(String name, int meta) {
        return OldItems.find(name, meta).stream().findFirst().map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static ItemStack hand(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    private static long number(String data, String key) {
        Matcher matcher = Pattern.compile("[{,]" + key + ":(\\d+)").matcher(data);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : 0;
    }
}
