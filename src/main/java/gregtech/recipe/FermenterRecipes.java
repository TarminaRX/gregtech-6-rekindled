package gregtech.recipe;

import com.google.gson.reflect.TypeToken;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ReferenceDataLoader;
import gregtech.registry.GTFluids;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What fluids turn into by themselves if they are left alone, such as juice into cider.
 *
 * <p>These are the exported recipes of the Fermenter that need nothing but its selector on 0, which is what a sealed
 * barrel stands for in the original. There is no Fermenter yet, so its other recipes are not read.
 */
public final class FermenterRecipes {
    private static final String SELECTOR = "gregapi:gt.integrated_circuit";

    /** One fluid that becomes another. */
    public record Fermenting(Fluid input, int inputAmount, Fluid output, int outputAmount, long energy) {
        /** Without a machine, every unit of energy takes a tick. */
        public long ticksFor(long amount) {
            return Math.ceilDiv(Math.max(1, energy) * Math.max(1, amount), Math.max(1, inputAmount));
        }

        public long resultOf(long amount) {
            return MaterialUnits.convert(amount, inputAmount, outputAmount, Rounding.DOWN);
        }
    }

    private record OldRecipeMap(List<OldRecipe> recipes) {}

    private record OldRecipe(List<OldItem> inputs, List<OldFluid> fluidInputs, List<OldFluid> fluidOutputs,
                             long eut, long duration, boolean enabled) {
        boolean needsOnlyFluid() {
            return enabled && inputs.size() == 1 && inputs.getFirst().equals(new OldItem(SELECTOR, 0))
                    && fluidInputs.size() == 1 && fluidOutputs.size() == 1;
        }
    }

    private record OldItem(String item, int meta) {}

    private record OldFluid(String fluid, int amount) {}

    private static final Map<Fluid, Fermenting> BY_INPUT = read();

    private FermenterRecipes() {}

    /** Reads the data, if that has not happened yet. */
    public static void load() {}

    public static Optional<Fermenting> find(FluidStack fluid) {
        return Optional.ofNullable(BY_INPUT.get(fluid.getFluid()));
    }

    static int size() {
        return BY_INPUT.size();
    }

    private static Map<Fluid, Fermenting> read() {
        Map<Fluid, Fermenting> recipes = new HashMap<>();
        for (OldRecipe old : ReferenceDataLoader.read(
                "recipes/gt.recipe.fermenter.json.gz", new TypeToken<OldRecipeMap>() {}).recipes()) {
            if (!old.needsOnlyFluid()) continue;
            OldFluid input = old.fluidInputs().getFirst();
            OldFluid output = old.fluidOutputs().getFirst();
            Fermenting recipe = new Fermenting(GTFluids.get(input.fluid()), input.amount(),
                    GTFluids.get(output.fluid()), output.amount(), Math.abs(old.eut() * old.duration()));
            // A barrel cannot hold on to gas while it works.
            if (GTFluids.isGas(new FluidStack(recipe.input(), 1)) || GTFluids.isGas(new FluidStack(recipe.output(), 1))) continue;
            recipes.putIfAbsent(recipe.input(), recipe);
        }
        return Map.copyOf(recipes);
    }
}
