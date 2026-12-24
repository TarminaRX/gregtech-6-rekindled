package gregtech.recipe;

import com.google.gson.JsonObject;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The machines that turn, cut, roll and bend, compared with the export in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class FormingMachineRecipesTest {
    private static void compare(RecipeMap map, int same, Map<String, Integer> missing) {
        RecipeComparison comparison = RecipeComparison.withRules(map, FormingMachineRecipesTest::groupOf);
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        comparison.assertNothingElse();
        assertEquals(same, compared);
    }

    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        String block = name.replaceFirst("^block\\.", "");
        if (name.startsWith("stone.")) return "shapes of rocks";
        if (name.startsWith("meta.storage.")) return "storage blocks";
        if (stack.has("prefix") && stack.get("prefix").getAsString().startsWith("wire")) return "wires";
        if (block.matches("(log|beam|planks|sapling|stick).*")) return "wood";
        if (block.matches("(concrete|asphalt|cfoam|glass).*")) return "building blocks";
        // They are batteries in the original.
        if (name.equals("multitileentity") && stack.has("prefix")) return "energy crystals";
        return switch (name) {
            case "double_stone_slab" -> "vanilla blocks without an item";
            case "multiitem.food" -> "balls of clay and dough";
            case "multiitem.randomtools" -> "small items";
            default -> name;
        };
    }

    @Test
    void lathe(MinecraftServer server) {
        compare(LatheRecipes.LATHE, 2419, Map.of("small items", 3, "energy crystals", 6, "wood", 100));
    }

    @Test
    void buzzsaw(MinecraftServer server) {
        compare(CutterRecipes.CUTTER, 23_701, Map.of("shapes of rocks", 2410, "wood", 710, "building blocks", 560,
                "energy crystals", 48, "small items", 20, "vanilla blocks without an item", 5));
    }

    @Test
    void rollingMill(MinecraftServer server) {
        compare(RollingMillRecipes.ROLLING_MILL, 2431, Map.of("balls of clay and dough", 7));
    }

    @Test
    void rollBender(MinecraftServer server) {
        compare(RollBenderRecipes.ROLL_BENDER, 939, Map.of("small items", 1));
    }

    @Test
    void rollFormer(MinecraftServer server) {
        compare(RollFormerRecipes.ROLL_FORMER, 28, Map.of());
    }

    @Test
    void clusterMill(MinecraftServer server) {
        compare(ClusterMillRecipes.CLUSTER_MILL, 307, Map.of());
    }

    @Test
    void wiremill(MinecraftServer server) {
        compare(WiremillRecipes.WIREMILL, 424, Map.of("wires", 31));
    }

    @Test
    void sandingMachine(MinecraftServer server) {
        compare(SharpenerRecipes.SHARPENER, 7635, Map.of("energy crystals", 2));
    }
}
