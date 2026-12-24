package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** A source whose recipes can also need fluids. */
public interface FluidRecipeSource extends RecipeSource {
    @Override
    Optional<MachineRecipe> find(Level level, MachineInputs inputs);

    @Override
    default Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return find(level, new MachineInputs(inputs, List.of()));
    }
}
