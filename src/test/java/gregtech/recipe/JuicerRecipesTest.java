package gregtech.recipe;

import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

/** Compares the juicer with the export, in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class JuicerRecipesTest {
    @Test
    void juicer(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(JuicerRecipes.JUICER, HeatMachineRecipesTest::groupOf);
        comparison.assertNothingElse();
        int same = comparison.assertSame();
        Growth.check(Map.of("food", 51), comparison.missing(), 45, same);
    }
}
