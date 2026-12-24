package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.registry.GTElectric;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares polarizers and magnetic separators with the export, in both directions, and makes the first magnets by hand. */
@ExtendWith(EphemeralTestServerProvider.class)
class MagnetismRecipesTest {
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        if (name.equals("meta.ingotHot")) return "hot ingots";
        return name.equals("block.sands") ? "mineral sands" : HeatMachineRecipesTest.groupOf(stack);
    }

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        comparison.assertNothingElse();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    /** Machines of the original cannot use hot ingots either, see {@link MaterialSwapRecipes}. */
    @Test
    void polarizer(MinecraftServer server) {
        check(RecipeComparison.withRules(PolarizerRecipes.POLARIZER, MagnetismRecipesTest::groupOf), 910, Map.of("storage blocks", 22, "hot ingots", 11));
        assertTrue(PolarizerRecipes.POLARIZER.find(null, List.of(stack("ingotHot", "Iron", 1))).isEmpty());
        assertTrue(PolarizerRecipes.POLARIZER.find(null, List.of(stack("scrapGt", "Iron", 1))).isPresent());
    }

    @Test
    void magneticSeparator(MinecraftServer server) {
        check(RecipeComparison.of(MagneticSeparatorRecipes.MAGNETIC_SEPARATOR, MagnetismRecipesTest::groupOf), 173, Map.of("storage blocks", 3, "mineral sands", 3));
    }

    /** Every kind of iron and of redstone that the original takes. */
    @Test
    void rodsBecomeMagneticByHand(MinecraftServer server) {
        Map<String, List<Item>> groups = ReferenceRecipes.readMatching("oredict.json.gz",
                        entry -> List.of("stickAnyIron", "stickLongAnyIron", "itemRedstone").contains(entry.get("name").getAsString())).stream()
                .collect(Collectors.toMap(entry -> entry.get("name").getAsString(), entry -> ReferenceRecipes.stream(entry.getAsJsonArray("items"))
                        .flatMap(item -> OriginalItems.itemsFor(item.getAsJsonObject()).stream()).toList()));
        assertEquals(Map.of("stickAnyIron", 8, "stickLongAnyIron", 8, "itemRedstone", 8),
                groups.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, group -> group.getValue().size())));

        List<JsonObject> recipes = ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.get("type").getAsString().equals("shapeless")
                && recipe.has("output") && recipe.getAsJsonObject("output").has("material")
                && recipe.getAsJsonObject("output").get("material").getAsString().equals("IronMagnetic")
                && recipe.getAsJsonObject("output").get("prefix").getAsString().startsWith("stick"));
        assertEquals(2, recipes.size());
        for (JsonObject recipe : recipes) {
            List<String> names = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(JsonElement::getAsJsonObject)
                    .map(input -> input.get("ore").getAsString()).toList();
            ItemStack expected = OriginalItems.stackFor(recipe.getAsJsonObject("output")).orElseThrow();
            for (Item rod : groups.get(names.getFirst())) {
                for (Item redstone : groups.get("itemRedstone")) {
                    ItemStack made = craftMagnet(server, rod, names.size() - 1, redstone);
                    assertTrue(ItemStack.matches(expected, made), rod + " with " + redstone + " gives " + made);
                    assertTrue(craftMagnet(server, rod, names.size() - 2, redstone).isEmpty(), "Less is not enough");
                }
            }
            String form = recipe.getAsJsonObject("output").get("prefix").getAsString();
            assertTrue(craftMagnet(server, stack(form, "Steel", 1).getItem(), names.size() - 1, groups.get("itemRedstone").getFirst()).isEmpty());
        }
    }

    private static ItemStack craftMagnet(MinecraftServer server, Item rod, int count, Item redstone) {
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < grid.length; i++) grid[i] = i < count ? new ItemStack(redstone) : i == count ? new ItemStack(rod) : ItemStack.EMPTY;
        return Crafting.craft(server, 3, 3, grid);
    }

    /** A dynamo takes a magnet, and nothing else that needs electricity. */
    @Test
    void handmadeMagnetsAreEnoughForADynamo(MinecraftServer server) {
        ItemStack magnet = craftMagnet(server, stack("stickLong", "Iron", 1).getItem(), 8, stack("dust", "Redstone", 1).getItem());
        ItemStack screw = stack("screw", "SteelGalvanized", 1);
        ItemStack gear = stack("gearGt", "SteelGalvanized", 1);
        ItemStack coil = coil("dynamo/electric/lv");
        ItemStack dynamo = Crafting.craft(server, 3, 3, screw, gear, screw,
                coil, stack("casingMachineDouble", "SteelGalvanized", 1), coil,
                screw, magnet, GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood")));
        assertEquals("dynamo/electric/lv", BuiltInRegistries.ITEM.getKey(dynamo.getItem()).getPath());
    }

    /** The wire in the middle of the left column of the original's recipe. */
    private static ItemStack coil(String machine) {
        int id = GTElectric.machines().filter(block -> block.getId().equals(GregTech.id(machine))).findFirst().orElseThrow().get().definition().id();
        JsonObject recipe = ReferenceRecipes.readMatching("crafting.json.gz", candidate -> candidate.has("output")
                && candidate.getAsJsonObject("output").get("item").getAsString().equals("gregtech:gt.multitileentity")
                && candidate.getAsJsonObject("output").get("meta").getAsInt() == id).getFirst();
        String wire = recipe.getAsJsonArray("inputs").get(3).getAsJsonObject().get("ore").getAsString();
        assertTrue(wire.startsWith("wireGt01"), wire);
        String material = wire.substring("wireGt01".length());
        return stack("wireGt01", material.equals("AnyCopper") ? "Copper" : material, 1);
    }

    private static ItemStack stack(String form, String material, int count) {
        return new ReferenceRecipes.Entry(form, material, count).toStack();
    }
}
