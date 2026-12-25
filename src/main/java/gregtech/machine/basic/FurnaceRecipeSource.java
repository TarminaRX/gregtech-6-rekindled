package gregtech.machine.basic;

import gregtech.fluid.CookingOil;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Lets machines do everything a normal furnace can, including the recipes of other mods and data packs. */
public final class FurnaceRecipeSource implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;

    /** Remembers the last recipe, because machines ask for the same one again and again. */
    private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> furnace =
            RecipeManager.createCheck(RecipeType.SMELTING);

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        SingleRecipeInput input = new SingleRecipeInput(inputs.getFirst());
        return furnace.getRecipeFor(input, level).flatMap(recipe -> convert(recipe, input, level));
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return find(level, inputs.items()).map(recipe -> CookingOil.apply(recipe, inputs));
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return CookingOil.is(input);
    }

    /** More than one if other mods or data packs smelt the same item into different things. */
    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        SingleRecipeInput input = new SingleRecipeInput(inputs.items().getFirst());
        Optional<RecipeHolder<SmeltingRecipe>> first = furnace.getRecipeFor(input, level);
        if (first.isEmpty()) return List.of();
        Stream<RecipeHolder<SmeltingRecipe>> others = level.getRecipeManager()
                .getRecipesFor(RecipeType.SMELTING, input, level).stream()
                .filter(recipe -> !recipe.equals(first.get()));
        return Stream.concat(first.stream(), others).flatMap(recipe -> convert(recipe, input, level).stream())
                .map(recipe -> CookingOil.apply(recipe, inputs)).toList();
    }

    /** Only what some smelting recipe takes, in the order of the items, instead of every item there is. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        Set<Item> smeltable = new HashSet<>();
        for (RecipeHolder<SmeltingRecipe> recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
            for (Ingredient ingredient : recipe.value().getIngredients()) for (ItemStack stack : ingredient.getItems()) smeltable.add(stack.getItem());
        }
        return BuiltInRegistries.ITEM.stream().filter(smeltable::contains)
                .flatMap(item -> findAll(level, new MachineInputs(List.of(new ItemStack(item)), List.of())).stream());
    }

    private static Optional<MachineRecipe> convert(RecipeHolder<SmeltingRecipe> recipe, SingleRecipeInput input, Level level) {
        ItemStack output = recipe.value().assemble(input, level.registryAccess());
        if (output.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(
                List.of(input.item().copyWithCount(1)), List.of(output), ENERGY_PER_TICK, DURATION));
    }
}
