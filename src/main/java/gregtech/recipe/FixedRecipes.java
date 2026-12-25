package gregtech.recipe;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Recipes for one piece of a certain item each, for everything that does not follow a rule. */
public final class FixedRecipes implements RecipeSource {
    private final Map<Item, MachineRecipe> recipes;

    private FixedRecipes(Map<Item, MachineRecipe> recipes) {
        this.recipes = Map.copyOf(recipes);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return Optional.ofNullable(recipes.get(inputs.getFirst().getItem()));
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return recipes.values().stream();
    }

    public boolean contains(Item input) {
        return recipes.containsKey(input);
    }

    public int size() {
        return recipes.size();
    }

    /** Collects recipes, and complains about mistakes in them. */
    static final class Builder {
        private final Map<Item, MachineRecipe> recipes = new HashMap<>();
        private final long energyPerTick;

        Builder(long energyPerTick) {
            this.energyPerTick = energyPerTick;
        }

        Builder add(Item input, ItemStack output, long duration) {
            return add(input, RecipeOutput.certain(output), duration);
        }

        Builder add(Item input, RecipeOutput output, long duration) {
            MachineRecipe recipe = new MachineRecipe(
                    List.of(new ItemStack(input)), List.of(output), List.of(), energyPerTick, duration);
            if (recipes.put(input, recipe) != null) throw new IllegalArgumentException("Two recipes for " + input);
            return this;
        }

        FixedRecipes build() {
            return new FixedRecipes(recipes);
        }
    }
}
