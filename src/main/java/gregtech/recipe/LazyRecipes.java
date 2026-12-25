package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** A few recipes written in code. They are created when they are first needed, because items have to be registered before. */
public final class LazyRecipes implements FluidRecipeSource {
    private final Supplier<IndexedRecipes> recipes;

    public LazyRecipes(Supplier<List<MachineRecipe>> recipes) {
        this.recipes = Suppliers.memoize(() -> new IndexedRecipes(recipes.get()));
    }

    @Override
    public void prepare() {
        recipes.get();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return recipes.get().find(level, inputs);
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return recipes.get().findAll(level, inputs);
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return recipes.get().examples(level);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return recipes.get().accepts(level, input);
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return recipes.get().accepts(level, input);
    }
}
