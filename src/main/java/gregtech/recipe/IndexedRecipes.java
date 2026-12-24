package gregtech.recipe;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A list of recipes that is never searched from start to end.
 *
 * <p>Each recipe is filed under a single one of its ingredients: the one that the fewest recipes need. A tag or an
 * extruder shape is part of hundreds of recipes, but the fluid or the item next to it hardly ever is.
 *
 * <p>If several recipes match, the one that comes first in the list counts, as in the original.
 */
public final class IndexedRecipes implements FluidRecipeSource {
    private record Entry(int position, MachineRecipe recipe) implements Comparable<Entry> {
        @Override
        public int compareTo(Entry other) {
            return Integer.compare(position, other.position);
        }

        /** Whether there is enough of everything. Whatever else is there does not matter. */
        boolean matches(MachineInputs inputs) {
            for (RecipeInput needed : recipe.inputs()) if (!contains(inputs.items(), needed)) return false;
            for (FluidStack needed : recipe.fluidInputs()) if (!contains(inputs.fluids(), needed)) return false;
            return true;
        }

        private static boolean contains(List<ItemStack> items, RecipeInput needed) {
            for (ItemStack present : items) if (needed.isIn(present)) return true;
            return false;
        }

        private static boolean contains(List<FluidStack> fluids, FluidStack needed) {
            for (FluidStack present : fluids) {
                if (present.getAmount() >= needed.getAmount() && FluidStack.isSameFluidSameComponents(present, needed)) return true;
            }
            return false;
        }
    }

    private final List<MachineRecipe> recipes;
    /** Everything that any recipe needs. */
    private final Set<Item> items = new HashSet<>();
    private final Set<Fluid> fluids = new HashSet<>();
    /** By item or fluid. */
    private final Map<Object, List<Entry>> index = new HashMap<>();

    public IndexedRecipes(List<MachineRecipe> recipes) {
        this.recipes = List.copyOf(recipes);
        Map<Object, Integer> uses = new HashMap<>();
        recipes.forEach(recipe -> ingredientsOf(recipe).forEach(ingredient -> uses.merge(ingredient, 1, Integer::sum)));
        for (int position = 0; position < recipes.size(); position++) {
            MachineRecipe recipe = recipes.get(position);
            Object rarest = ingredientsOf(recipe).min((first, second) -> uses.get(first) - uses.get(second))
                    .orElseThrow(() -> new IllegalArgumentException("A recipe needs nothing: " + recipe));
            index.computeIfAbsent(rarest, ingredient -> new ArrayList<>()).add(new Entry(position, recipe));
            recipe.inputs().forEach(input -> items.add(input.item().getItem()));
            recipe.fluidInputs().forEach(input -> fluids.add(input.getFluid()));
        }
    }

    private static Stream<Object> ingredientsOf(MachineRecipe recipe) {
        return Stream.concat(recipe.inputs().stream().map(input -> input.item().getItem()),
                recipe.fluidInputs().stream().map(FluidStack::getFluid));
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        List<Entry> matching = matching(inputs);
        return matching.isEmpty() ? Optional.empty() : Optional.of(Collections.min(matching).recipe);
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return matching(inputs).stream().distinct().sorted().map(Entry::recipe).toList();
    }

    /** In no particular order. A recipe comes up twice if its item is in two slots. */
    private List<Entry> matching(MachineInputs inputs) {
        List<Entry> matching = new ArrayList<>();
        for (ItemStack item : inputs.items()) addMatching(item.getItem(), inputs, matching);
        for (FluidStack fluid : inputs.fluids()) addMatching(fluid.getFluid(), inputs, matching);
        return matching;
    }

    private void addMatching(Object ingredient, MachineInputs inputs, List<Entry> matching) {
        for (Entry entry : index.getOrDefault(ingredient, List.of())) if (entry.matches(inputs)) matching.add(entry);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return items.contains(input.getItem());
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return fluids.contains(input.getFluid());
    }

    public List<MachineRecipe> recipes() {
        return recipes;
    }

    /** The most recipes that have to be compared for a single ingredient. */
    int longestSearch() {
        return index.isEmpty() ? 0 : Collections.max(index.values().stream().map(List::size).toList());
    }
}
