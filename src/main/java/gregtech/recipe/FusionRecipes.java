package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Fuses light elements.
 *
 * <p>Nearly all of these recipes have a negative {@link MachineRecipe#energyPerTick}: they give that much electricity in
 * every tick. Before any of them begins, the reactor has to be charged with its {@link #startEnergy}.
 */
public final class FusionRecipes {
    private static final String MAP = "gt.recipe.fusionreactor";

    public static final RecipeMap FUSION = ExportedRecipes.map(MAP);

    /** The original's "special value", which no other machine uses. */
    private record Start(List<ExportedRecipe.Fluid> fluidInputs, long special) {}

    private static final Supplier<Map<Map<Fluid, Integer>, Long>> START_ENERGIES = Suppliers.memoize(() -> {
        Map<Map<Fluid, Integer>, Long> energies = new HashMap<>();
        ReferenceDataLoader.readEach("recipes/" + MAP + ".json.gz", "recipes", Start.class, start -> {
            Map<Fluid, Integer> fluids = start.fluidInputs.stream()
                    .collect(Collectors.toMap(fluid -> GTFluids.get(fluid.fluid()), ExportedRecipe.Fluid::amount));
            if (energies.put(fluids, start.special) != null) throw new IllegalStateException("Two recipes fuse " + fluids);
        });
        return Map.copyOf(energies);
    });

    private FusionRecipes() {}

    /**
     * How much laser light the reactor needs before it starts with a recipe, but not when it goes on with the same one.
     *
     * @param recipe one of {@link #FUSION}
     */
    public static long startEnergy(MachineRecipe recipe) {
        Long energy = START_ENERGIES.get().get(recipe.fluidInputs().stream().collect(Collectors.toMap(FluidStack::getFluid, FluidStack::getAmount)));
        if (energy == null) throw new IllegalArgumentException("No fusion: " + recipe);
        return energy;
    }
}
