package gregtech.recipe;

import gregtech.registry.GTSelectorTags;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Compares machines that build things atom by atom with the original, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class FabricatorRecipesTest {

    private static void check(RecipeComparison comparison, int same, Map<String, Integer> missing) {
        int compared = comparison.assertSame();
        assertEquals(missing, comparison.missing(), compared + " recipes are the same");
        assertEquals(same, compared);
    }

    @Test
    void nanoscaleFabricator(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(NanoFabricatorRecipes.NANO_FABRICATOR, HeatMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        GTSelectorTags.all().forEach(tag -> comparison.assertNothingElse(tag.toStack()));
        check(comparison, 64, Map.of());
    }
}
