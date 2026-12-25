package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Decides between recipes when the ingredients of one are part of another, such as concrete and construction foam in a
 * mixer. It follows the original:
 *
 * <ol>
 *   <li>A machine stays with the recipe it found last, as long as there is some of each ingredient.
 *   <li>Otherwise it goes through the slots and then through the tanks, and takes a recipe for the first thing that is
 *       part of any.
 *   <li>If several recipes need that thing, the original leaves it to chance, which changes with every launch. Here the
 *       one with the most ingredients wins, because it could not be made otherwise.
 * </ol>
 *
 * <p>Amounts do not matter for any of this. If there is too little for the chosen recipe the machine waits, and does not
 * turn the last bit of concrete dust into something else while more sand is on its way.
 */
public final class ClashingRecipes implements FluidRecipeSource {
    private final List<CandidateSource> sources;

    public ClashingRecipes(CandidateSource... sources) {
        this.sources = List.of(sources);
    }

    @Override
    public void prepare() {
        sources.forEach(CandidateSource::prepare);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return find(level, inputs, new RecipeMemory());
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs, RecipeMemory memory) {
        MachineRecipe recipe = memory.last();
        if (recipe == null || !inputs.haveSomeOfEach(recipe)) {
            List<MachineRecipe> candidates = candidates(inputs);
            if (candidates.isEmpty()) return Optional.empty();
            recipe = candidates.getFirst();
            memory.remember(recipe);
        }
        return inputs.areEnoughFor(recipe) ? Optional.of(recipe) : Optional.empty();
    }

    /** Those with enough of everything. The first one is not what a machine would do if there is too little for that. */
    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return candidates(inputs).stream().filter(inputs::areEnoughFor).toList();
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return sources.stream().flatMap(source -> source.examples(level));
    }

    private List<MachineRecipe> candidates(MachineInputs inputs) {
        List<MachineRecipe> candidates = sources.stream().flatMap(source -> source.candidates(inputs).stream()).toList();
        if (candidates.size() < 2) return candidates;
        return candidates.stream().sorted(Comparator.<MachineRecipe>comparingInt(inputs::firstPlaceOf)
                .thenComparing(ClashingRecipes::numberOfIngredients, Comparator.reverseOrder())).toList();
    }

    private static int numberOfIngredients(MachineRecipe recipe) {
        return recipe.inputs().size() + recipe.fluidInputs().size();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return sources.stream().anyMatch(source -> source.accepts(input));
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return sources.stream().anyMatch(source -> source.accepts(input));
    }
}
