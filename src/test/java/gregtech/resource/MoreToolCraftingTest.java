package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTMoreTools;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolWear;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.core.registries.BuiltInRegistries;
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
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts the special tools, their heads and the molds made with them, and compares them with the original in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class MoreToolCraftingTest {
    private static final Set<String> HEADS = Set.of("toolHeadAxeDouble", "toolHeadBuilderwand", "toolHeadConstructionPickaxe", "toolHeadPickaxeGem", "toolHeadPlow",
            "toolHeadSense", "toolHeadSpade", "toolHeadUniversalSpade", "toolHeadRawUniversalSpade");
    private static final int LAST_MOLD = 929;
    private static final int FIRST_MOLD = 900;

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        Set<Integer> tools = GTMoreTools.entries().stream().map(GTMoreTools.Entry::originalId).collect(Collectors.toSet());
        Map<String, Integer> same = new TreeMap<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> different = new ArrayList<>();
        OriginalGrid.recipesFor(output -> output.has("prefix") && HEADS.contains(output.get("prefix").getAsString())
                || output.get("item").getAsString().equals("gregtech:gt.metatool.01") && tools.contains(output.get("meta").getAsInt())).forEach(recipe -> {
            JsonObject output = recipe.getAsJsonObject("output");
            ItemStack expected = OriginalGrid.output(output);
            String kind = output.has("prefix") ? output.get("prefix").getAsString() : BuiltInRegistries.ITEM.getKey(expected.getItem()).getPath();
            var result = expected.isEmpty() ? Optional.<ItemStack>empty() : OriginalGrid.craft(server, recipe);
            if (result.isEmpty()) {
                missing.merge(kind, 1, Integer::sum);
            } else if (ItemStack.matches(expected, result.get())) {
                same.merge(kind, 1, Integer::sum);
                if (result.get().getItem() instanceof MaterialToolItem) assertEquals(
                        Long.parseLong(OriginalGrid.find(output.get("nbt").getAsString(), "j:(\\d+)").orElse("1")), ToolWear.maximum(result.get()), output::toString);
            } else {
                different.add(recipe.get("inputs") + " -> " + describe(expected) + " but was " + describe(result.get()));
            }
        });
        assertEquals("", different.stream().limit(30).collect(Collectors.joining("\n")), different.size() + " differ");

        Map<ResourceLocation, String> files = new HashMap<>();
        MoreToolCrafting.addTo(files);
        Map<String, Integer> own = new TreeMap<>();
        files.keySet().stream().map(file -> file.getPath().split("/")[1].replaceAll("_from_.*|\\.json", "")).forEach(kind -> own.merge(kind, 1, Integer::sum));
        assertEquals(8, own.remove("clay_mold"));
        same.keySet().stream().filter(kind -> kind.startsWith("toolHead")).toList().forEach(kind -> same.put(kind.replaceAll("(?=[A-Z])", "_").toLowerCase(), same.remove(kind)));
        // Clubs of rocks are one recipe for all of them, see ToolData. Bones are the fifth handle there.
        assertEquals(759, same.get("club"));
        assertTrue(own.remove("club") <= same.get("club") - 4 * 79 + 8);
        same.keySet().retainAll(own.keySet());
        same.merge("tool_head_spade", -1, Integer::sum); // The one of rainbowood is in TreeCrafting.
        assertEquals(same, own);
        Growth.atLeast(8004 - 759 - 1, same.values().stream().mapToInt(Integer::intValue).sum(), "waiting: " + missing);
    }

    private static String describe(ItemStack stack) {
        ToolMaterials materials = stack.get(GTDataComponents.TOOL_MATERIALS);
        return stack + (materials == null ? "" : " of " + materials.head().name() + " and " + materials.handle().name());
    }

    @Test
    void headsGoOnTheSameRodsAsInTheOriginal(MinecraftServer server) {
        Map<String, Integer> compared = new TreeMap<>();
        for (JsonElement element : ReferenceRecipes.read("recipes/gt.recipe.toolhead.json.gz").getAsJsonObject().getAsJsonArray("recipes")) {
            JsonObject original = element.getAsJsonObject().getAsJsonArray("outputs").get(0).getAsJsonObject();
            ItemStack expected = OriginalGrid.output(original);
            if (expected.isEmpty() || GTTools.all().stream().anyMatch(expected::is)) continue;
            var inputs = element.getAsJsonObject().getAsJsonArray("inputs");
            JsonObject head = inputs.get(0).getAsJsonObject();
            Material rod = MaterialCatalog.get().material(inputs.get(2).getAsJsonObject().get("material").getAsString());
            ItemStack tool = Crafting.craft(server, 2, 1, new ItemStack(OriginalGrid.itemsOf(head).iterator().next()), MaterialItemLookup.stack("stick", rod, 1));
            assertTrue(tool.is(expected.getItem()), () -> original + " became " + tool);
            assertEquals(new ToolMaterials(expected.get(GTDataComponents.TOOL_MATERIALS).head(), rod), tool.get(GTDataComponents.TOOL_MATERIALS));
            assertEquals(Long.parseLong(OriginalGrid.find(original.get("nbt").getAsString(), "j:(\\d+)").orElse("1")), ToolWear.maximum(tool), original.toString());
            compared.merge(BuiltInRegistries.ITEM.getKey(tool.getItem()).getPath(), 1, Integer::sum);
        }
        assertEquals(Map.of("builder_wand", 521, "construction_pickaxe", 521, "double_axe", 521, "gem_pickaxe", 182, "plow", 773, "sense", 773, "spade", 773), compared);
    }

    @Test
    void toolsPressTheirShapeIntoClay(MinecraftServer server) {
        List<JsonObject> recipes = OriginalGrid.recipesFor(output -> output.get("item").getAsString().equals(OldItems.SMALL_THINGS)
                && output.get("meta").getAsInt() >= FIRST_MOLD && output.get("meta").getAsInt() <= LAST_MOLD).filter(recipe -> recipe.toString().contains("gt.metatool")).toList();
        assertEquals(19, recipes.size());
        for (JsonObject recipe : recipes) {
            ItemStack expected = OriginalGrid.output(recipe.getAsJsonObject("output"));
            assertTrue(ItemStack.matches(expected, OriginalGrid.craft(server, recipe).orElseThrow()), expected.toString());
        }
    }

    /** What recipes accept as a certain tool. The names of the original are those of the tags without the underscores. */
    @Test
    void recipesTakeTheSameToolsAsInTheOriginal(MinecraftServer server) {
        Set<String> unknown = new TreeSet<>();
        for (String group : new TreeSet<>(OriginalGrid.groups())) {
            if (!group.startsWith("craftingTool") || group.equals("craftingToolSolderingMetal")) continue;
            String tag = group.substring("craftingTool".length()).replaceAll("(?<=[a-z])(?=[A-Z])", "_").toLowerCase();
            tag = switch (tag) {
                case "bending_cylinder_small" -> "small_bending_cylinder";
                default -> tag;
            };
            Set<Item> actual = new HashSet<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(GTTools.usableAs(tag)).forEach(item -> actual.add(item.value()));
            Set<Item> expected = OriginalGrid.group(group).stream().filter(item -> !(item instanceof ElectricToolItem)).collect(Collectors.toSet());
            actual.removeIf(item -> item instanceof ElectricToolItem);
            if (actual.isEmpty()) unknown.add(tag);
            else assertEquals(expected, actual, tag);
        }
        // No recipe asks for these.
        assertEquals(Set.of("drill", "jack_hammer", "mining_drill", "mixer", "shears"), unknown);
    }

    @Test
    void steelNuggetsMakeSparks(MinecraftServer server) {
        ItemStack nugget = MaterialItemLookup.stack("nugget", MaterialCatalog.get().material("Steel"), 1);
        assertTrue(Crafting.craft(server, 2, 2, nugget, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.FLINT)).is(Items.FLINT_AND_STEEL));
        assertTrue(Crafting.craft(server, 2, 1, new ItemStack(Items.IRON_INGOT), new ItemStack(Items.FLINT)).isEmpty());
    }
}
