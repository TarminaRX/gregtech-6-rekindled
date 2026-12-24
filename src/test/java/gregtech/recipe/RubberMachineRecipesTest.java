package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.registry.GTSelectorTags;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Compares coagulators, autoclaves and generifiers with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class RubberMachineRecipesTest {
    private static String groupOf(JsonObject stack) {
        String name = RecipeComparison.shortName(stack);
        return name.equals("block.grass") ? "grass that never changes" : HeatMachineRecipesTest.groupOf(stack);
    }

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    @Test
    void coagulator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(CoagulatorRecipes.COAGULATOR, RubberMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        check(comparison, 3, Map.of("food", 2));
    }

    @Test
    void autoclave(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(AutoclaveRecipes.AUTOCLAVE, RubberMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        GTSelectorTags.all().forEach(tag -> comparison.assertNothingElse(tag.toStack()));
        check(comparison, 12 + 378, Map.of("food", 2));
    }

    @Test
    void generifier(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.withRules(GenerifierRecipes.GENERIFIER, RubberMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        check(comparison, 8968, Map.of("storage blocks", 748, "wood", 283, "shapes of rocks", 193, "food", 29,
                "machines, wires and bushes", 7, "clay in the ground", 5, "books", 1, "grass that never changes", 1));
    }
}
