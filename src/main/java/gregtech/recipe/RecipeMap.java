package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * All recipes of one kind of machine. Sources are asked in order and the first match wins.
 *
 * @param name        name in the original mod without the {@code gt.recipe.} part, such as {@code anvil}
 * @param inputSlots  number of item input slots
 * @param outputSlots number of item output slots
 */
public record RecipeMap(String name, int inputSlots, int outputSlots, List<RecipeSource> sources) {

    public RecipeMap {
        sources = List.copyOf(sources);
    }

    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return sources.stream().flatMap(source -> source.find(level, inputs).stream()).findFirst();
    }

    /** All recipes that these inputs are enough for, starting with the one {@link #find} returns. */
    public List<MachineRecipe> findAll(Level level, List<ItemStack> inputs) {
        return sources.stream().flatMap(source -> source.findAll(level, inputs).stream()).toList();
    }

    /** Whether an item is part of any recipe. */
    public boolean accepts(Level level, ItemStack input) {
        return sources.stream().anyMatch(source -> source.accepts(level, input));
    }
}
