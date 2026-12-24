package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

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
}
