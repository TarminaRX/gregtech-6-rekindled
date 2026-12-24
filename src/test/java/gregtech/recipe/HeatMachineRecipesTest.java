package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTMachines;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The machines that run on heat, apart from the extruder. */
@ExtendWith(EphemeralTestServerProvider.class)
class HeatMachineRecipesTest {
    private static RecipeMap recipesOf(String machine) {
        return GTMachines.basicMachines(machine).getFirst().get().type().recipes();
    }

    private static void compare(String machine, int same, Map<String, Integer> missing) {
        RecipeComparison comparison = RecipeComparison.of(recipesOf(machine), HeatMachineRecipesTest::groupOf);
        int compared = comparison.assertSame();
        comparison.assertNothingElse();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        String block = name.replaceFirst("^block\\.", "");
        if (name.startsWith("meta.storage.")) return "storage blocks";
        if (name.startsWith("stone.")) return "shapes of rocks";
        if (name.startsWith("armor.")) return "armour";
        if (name.startsWith("multiitem.")) return name.substring("multiitem.".length());
        if (name.startsWith("multitileentity")) return "machines, wires and bushes";
        if (name.startsWith("meta.") || name.equals("metatool.01")) return name;
        if (name.equals("double_stone_slab") || name.equals("lit_furnace")) return "vanilla blocks without an item";
        if (block.matches("(log|beam|planks).*")) return "wood";
        if (block.matches("(bale|flower|lilypad).*")) return "plants";
        if (block.matches("(concrete|asphalt|cfoam|glass|rail|bars|spikes).*")) return "building blocks";
        return block.equals("diggable") ? "clay in the ground" : name;
    }

    @Test
    void smelter(MinecraftServer server) {
        compare("smelter", 19_026, Map.ofEntries(Map.entry("machines, wires and bushes", 1312), Map.entry("storage blocks", 780),
                Map.entry("building blocks", 402), Map.entry("shapes of rocks", 400), Map.entry("technological", 23), Map.entry("randomtools", 29),
                Map.entry("armour", 13), Map.entry("vanilla blocks without an item", 8), Map.entry("food", 4), Map.entry("books", 2),
                Map.entry("wood", 2), Map.entry("plants", 1)));
    }

    @Test
    void melter(MinecraftServer server) {
        compare("melter", 5845, Map.ofEntries(Map.entry("machines, wires and bushes", 348), Map.entry("storage blocks", 212),
                Map.entry("shapes of rocks", 190), Map.entry("building blocks", 143), Map.entry("randomtools", 22), Map.entry("armour", 13),
                Map.entry("technological", 4), Map.entry("vanilla blocks without an item", 8), Map.entry("food", 4), Map.entry("books", 2)));
    }

    @Test
    void dryer(MinecraftServer server) {
        compare("dryer", 75, Map.of("wood", 74, "building blocks", 28, "plants", 21, "food", 13, "clay in the ground", 6));
    }

    @Test
    void roaster(MinecraftServer server) {
        compare("roaster", 107, Map.of("storage blocks", 8));
    }

    @Test
    void distillery(MinecraftServer server) {
        compare("distillery", 1517, Map.of());
    }

    @Test
    void fermenter(MinecraftServer server) {
        compare("fermenter", 2251, Map.of("plants", 2240, "food", 1102, "storage blocks", 640, "machines, wires and bushes", 128, "wood", 74));
    }

    @Test
    void crystallisationCrucible(MinecraftServer server) {
        compare("crystallisation_crucible", 132, Map.of());
    }

    @Test
    void laminator(MinecraftServer server) {
        compare("laminator", 1, Map.of("machines, wires and bushes", 286, "wood", 208, "food", 3));
    }

    @Test
    void steamCracker(MinecraftServer server) {
        compare("steam_cracker", 7746, Map.of());
    }

    @Test
    void catalyticCracker(MinecraftServer server) {
        compare("catalytic_cracker", 3, Map.of());
    }

    @Test
    void meltingFollowsTheRulesOfTheOriginal(MinecraftServer server) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        assertTrue(SmelterRecipes.SMELTER.find(null, List.of(sword)).isPresent());
        sword.setDamageValue(1);
        assertTrue(SmelterRecipes.SMELTER.find(null, List.of(sword)).isEmpty(), "Worn tools are refused");
        assertTrue(SmelterRecipes.SMELTER.find(null, List.of(new ItemStack(Items.WATER_BUCKET))).isEmpty());
        // Metals that need more than a furnace are only for smelters.
        ItemStack tungsten = new ReferenceRecipes.Entry("ingot", "Tungsten", 1).toStack();
        assertTrue(SmelterRecipes.SMELTER.find(null, List.of(tungsten)).isPresent());
        assertTrue(SmelterRecipes.MELTER.find(null, List.of(tungsten)).isEmpty());
    }

    /** Machines look for recipes often, so no ingredient may lead to a long list. */
    @Test
    void searchesAreShort(MinecraftServer server) {
        for (String machine : List.of("roaster", "distillery", "extruder", "dryer", "laminator", "fermenter", "crystallisation_crucible", "catalytic_cracker")) {
            for (RecipeSource source : recipesOf(machine).sources()) {
                if (!(source instanceof ExportedRecipes exported)) continue;
                int longest = new IndexedRecipes(exported.recipes()).longestSearch();
                assertTrue(longest <= 28, machine + " compares " + longest + " recipes");
            }
        }
    }
}
