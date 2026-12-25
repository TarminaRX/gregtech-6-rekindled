package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import gregtech.fluid.FluidContainers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Everything a canning machine can do. As in the original, it only looks at what else could hold a fluid if there is no
 * recipe for what is in the machine, not even one that still waits for more.
 */
final class CannerSource implements FluidRecipeSource {
    private record Fixed(List<CandidateSource> sources, ClashingRecipes recipes) {
        static Fixed of(CandidateSource... sources) {
            return new Fixed(List.of(sources), new ClashingRecipes(sources));
        }

        boolean hasCandidate(MachineInputs inputs) {
            return sources.stream().anyMatch(source -> !source.candidates(inputs).isEmpty());
        }
    }

    private final CandidateSource exported;
    private final Supplier<Fixed> fixed;

    /** @param exported those that follow no rule */
    CannerSource(CandidateSource exported) {
        this.exported = exported;
        fixed = Suppliers.memoize(() -> Fixed.of(exported, new IndexedRecipes(
                Stream.concat(CannerTubes.recipes().stream(), CannerContainers.recipes().stream()).toList())));
    }

    /** The rules have to wait for the first machine, because buckets only learn what they hold after the setup of all mods. */
    @Override
    public void prepare() {
        exported.prepare();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return find(level, inputs, new RecipeMemory());
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs, RecipeMemory memory) {
        return fixed.get().hasCandidate(inputs) ? fixed.get().recipes.find(level, inputs, memory) : CannerContainers.find(inputs);
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return fixed.get().hasCandidate(inputs) ? fixed.get().recipes.findAll(level, inputs) : CannerContainers.find(inputs).stream().toList();
    }

    /** Tanks that can be filled with anything are worked out in the machine, as in the original, and are not listed. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return fixed.get().sources.stream().flatMap(source -> source.examples(level));
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        // All potions are the same item, and some of today's are no fluid.
        if (input.getItem() instanceof PotionItem) return !FluidContainers.contentsOf(input).isEmpty();
        return fixed.get().recipes.accepts(level, input) || CannerContainers.isTank(input);
    }

    /** Whatever it is, there could be a drum for it. */
    @Override
    public boolean accepts(Level level, FluidStack input) {
        return true;
    }
}
