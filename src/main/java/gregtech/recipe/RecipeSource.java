package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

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

    /** The same with fluids, which only a {@link FluidRecipeSource} looks at. */
    default Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return find(level, inputs.items());
    }

    /** The same for a machine that remembers its last recipe, which only matters to {@link ClashingRecipes}. */
    default Optional<MachineRecipe> find(Level level, MachineInputs inputs, RecipeMemory memory) {
        return find(level, inputs);
    }

    /**
     * All recipes that these inputs are enough for, starting with the one {@link #find} returns.
     *
     * <p>The default suits rules that never compete with each other, which is nearly all of them.
     */
    default List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return find(level, inputs).stream().toList();
    }

    /**
     * Whether an item is part of any recipe, which decides if automation may insert it.
     *
     * <p>The default only suits recipes with a single input. Sources with more inputs have to override it.
     */
    default boolean accepts(Level level, ItemStack input) {
        return find(level, List.of(input)).isPresent();
    }

    /**
     * The same for a machine with other things in it, which matters if there is a plan.
     *
     * @param present see {@link #find}
     */
    default boolean accepts(Level level, ItemStack input, MachineInputs present) {
        return accepts(level, input);
    }

    /** Whether the machine has a slot for a USB stick. Its content is the last of the {@link MachineInputs#items}. */
    default boolean needsPlan() {
        return false;
    }

    /** Whether an item may go into that slot. */
    default boolean isPlan(ItemStack stack) {
        return false;
    }

    /**
     * Reads data and checks it, once all items exist and before the game starts. Sources are created before there are
     * any items, so they have to wait with everything that needs some.
     */
    default void prepare() {}

    /** Whether a fluid is part of any recipe. */
    default boolean accepts(Level level, FluidStack input) {
        return false;
    }

    /**
     * What a recipe viewer shows: each recipe once, made when the stream gets that far.
     *
     * <p>The default puts every item into the first slot on its own, and every fluid into the first tank on its own. That
     * is enough for rules with a single input; a source with more inputs overrides it.
     */
    default Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.byTrying(this, level);
    }
}
