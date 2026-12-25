package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.recipe.FermenterRecipes.Fermenting;
import gregtech.registry.GTFluids;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(EphemeralTestServerProvider.class)
class FermenterRecipesTest {
    @Test
    void barrelsKnowEveryRecipeThatNeedsNothingElse(MinecraftServer server) {
        int compared = 0;
        for (JsonElement element : ReferenceRecipes.read("recipes/gt.recipe.fermenter.json.gz").getAsJsonObject().getAsJsonArray("recipes")) {
            JsonObject recipe = element.getAsJsonObject();
            JsonObject selector = recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
            if (!selector.get("item").getAsString().equals("gregapi:gt.integrated_circuit")) continue;
            JsonObject input = recipe.getAsJsonArray("fluidInputs").get(0).getAsJsonObject();
            JsonObject output = recipe.getAsJsonArray("fluidOutputs").get(0).getAsJsonObject();
            // Gas would escape, so a barrel does not make any.
            if (output.get("fluid").getAsString().equals("methane")) continue;
            Fermenting found = FermenterRecipes.find(new FluidStack(GTFluids.get(input.get("fluid").getAsString()), 1)).orElseThrow();
            assertEquals(GTFluids.get(output.get("fluid").getAsString()), found.output());
            // As much as the recipe asks for takes exactly as long as the recipe.
            assertEquals(output.get("amount").getAsLong(), found.resultOf(input.get("amount").getAsLong()));
            assertEquals(recipe.get("eut").getAsLong() * recipe.get("duration").getAsLong(), found.ticksFor(input.get("amount").getAsLong()));
            compared++;
        }
        Growth.atLeast(110, compared, "recipes for biomass");
        assertEquals(110, FermenterRecipes.size());
    }
}
