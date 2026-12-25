package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.stream.Stream;

/** Recipes for {@link ClashingRecipes} to choose from. */
public interface CandidateSource {
    /** All recipes that have some of each of their ingredients in the machine, whether that is enough or not. */
    List<MachineRecipe> candidates(MachineInputs inputs);

    /** Whether an item is part of any recipe. */
    boolean accepts(ItemStack input);

    /** Whether a fluid is part of any recipe. */
    boolean accepts(FluidStack input);

    /** See {@link RecipeSource#prepare}. */
    default void prepare() {}

    /** See {@link RecipeSource#examples}. The default only finds recipes with a single ingredient. */
    default Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.byTrying(inputs -> candidates(inputs).stream().filter(inputs::areEnoughFor).toList(), level);
    }
}
