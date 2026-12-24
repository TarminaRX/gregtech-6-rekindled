package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Finds recipes for given inputs.
 *
 * <p>GregTech has over 700,000 machine recipes, and most follow from rules such as "any crushed ore becomes its dust".
 * A source can work out the one recipe that is needed instead of storing all of them.
 */
@FunctionalInterface
public interface RecipeSource {
    /**
     * @param inputs contents of the input slots; empty slots are empty stacks. Must not be modified.
     * @return the recipe that these inputs are enough for
     */
    Optional<MachineRecipe> find(Level level, List<ItemStack> inputs);
}
