package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What a fermenter does, and what fluids turn into by themselves in a sealed barrel, such as juice into cider. */
public final class FermenterRecipes {
    /** One fluid that becomes another without any machine. */
    public record Fermenting(Fluid input, int inputAmount, Fluid output, int outputAmount, long energy) {
        /** Without a machine, every unit of energy takes a tick. */
        public long ticksFor(long amount) {
            return Math.ceilDiv(Math.max(1, energy) * Math.max(1, amount), Math.max(1, inputAmount));
        }

        public long resultOf(long amount) {
            return MaterialUnits.convert(amount, inputAmount, outputAmount, Rounding.DOWN);
        }
    }

    private static final ExportedRecipes EXPORTED = ExportedRecipes.of("gt.recipe.fermenter", recipe -> !makesBiomass(recipe));

    public static final RecipeMap FERMENTER = RecipeMap.of("gt.recipe.fermenter", List.of(EXPORTED, new BiomassRecipes()));

    /** Barrels ask every tick, so these are ready to use. */
    private static final Supplier<Map<Fluid, Fermenting>> IN_BARRELS = Suppliers.memoize(FermenterRecipes::findForBarrels);

    private FermenterRecipes() {}

    /** Reads the data, if that has not happened yet. */
    public static void load() {
        IN_BARRELS.get();
    }

    /** What a sealed barrel does with a fluid. */
    public static Optional<Fermenting> find(FluidStack fluid) {
        return Optional.ofNullable(IN_BARRELS.get().get(fluid.getFluid()));
    }

    static int size() {
        return IN_BARRELS.get().size();
    }

    private static boolean makesBiomass(ExportedRecipe recipe) {
        return recipe.fluidOutputs().stream().anyMatch(fluid -> fluid.fluid().equals(BiomassRecipes.BIOMASS));
    }

    /** In the original, a sealed barrel stands for a selector tag with the number 0. */
    private static Map<Fluid, Fermenting> findForBarrels() {
        Item selector = GTSelectorTags.all().getFirst().get();
        Map<Fluid, Fermenting> found = new HashMap<>();
        for (MachineRecipe recipe : EXPORTED.recipes()) {
            if (recipe.inputs().size() != 1 || !recipe.inputs().getFirst().item().is(selector)
                    || recipe.fluidInputs().size() != 1 || recipe.fluidOutputs().size() != 1) continue;
            FluidStack input = recipe.fluidInputs().getFirst();
            FluidStack output = recipe.fluidOutputs().getFirst();
            // A barrel cannot hold on to gas while it works.
            if (GTFluids.isGas(input) || GTFluids.isGas(output)) continue;
            found.putIfAbsent(input.getFluid(), new Fermenting(
                    input.getFluid(), input.getAmount(), output.getFluid(), output.getAmount(), Math.abs(recipe.totalEnergy())));
        }
        return Map.copyOf(found);
    }
}
