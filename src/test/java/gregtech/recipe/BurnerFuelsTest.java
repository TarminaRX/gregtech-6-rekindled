package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.registry.GTFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The fuels of burning boxes, diesel engines and fluidized beds, compared with the export in both directions. */
@ExtendWith(EphemeralTestServerProvider.class)
class BurnerFuelsTest {
    @Test
    void fluidFuelsAreThoseOfTheOriginal(MinecraftServer server) {
        compare(FuelMap.BURN, "fuels.burn", 49, "Burnable Fuels");
        compare(FuelMap.ENGINE, "fuels.engine", 21, "Engine Fuels");
    }

    private static void compare(FuelMap map, String name, int count, String displayName) {
        Set<String> expected = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.fixed(name)) {
            expected.add(texts(recipe, "fluidInputs") + " " + -recipe.get("eut").getAsLong() + " " + recipe.get("duration").getAsLong()
                    + " " + texts(recipe, "fluidOutputs"));
        }
        Set<String> actual = new HashSet<>();
        for (FuelMap.Fuel fuel : map.fuels()) {
            actual.add(texts(List.of(fuel.input())) + " " + fuel.power() + " " + fuel.duration() + " " + texts(fuel.outputs()));
        }
        assertEquals(expected, actual);
        assertEquals(count, actual.size());
        assertEquals(displayName, map.displayName());
    }

    private static List<String> texts(JsonObject recipe, String side) {
        return texts(ReferenceRecipes.stream(recipe.getAsJsonArray(side)).map(JsonElement::getAsJsonObject)
                .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList());
    }

    private static List<String> texts(List<FluidStack> fluids) {
        return fluids.stream().map(fluid -> fluid.getAmount() + " " + BuiltInRegistries.FLUID.getKey(fluid.getFluid())).toList();
    }

    @Test
    void fluidizedBedsBurnTheSameDust(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(FluidizedBedFuels.FUELS, RecipeComparison::shortName);
        Growth.check(Map.of(), comparison.missing(), 55, comparison.assertSame());
        comparison.assertNothingElse();
    }
}
