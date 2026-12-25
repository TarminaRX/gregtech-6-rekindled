package gregtech.recipe;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** Helps sources list their recipes for {@link RecipeSource#examples}. */
public final class RecipeExamples {
    /** Far more than any recipe asks for, and still less than a tank of the original can hold. */
    private static final int FULL_TANK = 1_000_000;

    private RecipeExamples() {}

    /** Every item there is, as a full stack. */
    public static Stream<ItemStack> allItems() {
        return BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).map(RecipeExamples::fullStack);
    }

    public static ItemStack fullStack(Item item) {
        return new ItemStack(item, item.getDefaultMaxStackSize());
    }

    /** Every fluid there is, as a full tank. Flowing variants are left out. */
    public static Stream<FluidStack> allFluids() {
        return BuiltInRegistries.FLUID.stream().filter(fluid -> fluid != Fluids.EMPTY && fluid.isSource(fluid.defaultFluidState()))
                .map(RecipeExamples::fullTank);
    }

    public static FluidStack fullTank(Fluid fluid) {
        return new FluidStack(fluid, FULL_TANK);
    }

    static Stream<MachineRecipe> byTrying(RecipeSource source, Level level) {
        Stream<MachineRecipe> fluids = source instanceof FluidRecipeSource
                ? allFluids().flatMap(fluid -> source.findAll(level, new MachineInputs(List.of(), List.of(fluid))).stream())
                : Stream.empty();
        return distinct(Stream.concat(
                allItems().flatMap(item -> source.findAll(level, new MachineInputs(List.of(item), List.of())).stream()), fluids));
    }

    static Stream<MachineRecipe> byTrying(Function<MachineInputs, List<MachineRecipe>> finder, Level level) {
        return distinct(Stream.concat(
                allItems().flatMap(item -> finder.apply(new MachineInputs(List.of(item), List.of())).stream()),
                allFluids().flatMap(fluid -> finder.apply(new MachineInputs(List.of(), List.of(fluid))).stream())));
    }

    /** Leaves out recipes that come up again as the same object, as those of a list do for each of their ingredients. */
    public static Stream<MachineRecipe> distinct(Stream<MachineRecipe> recipes) {
        Set<MachineRecipe> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        return recipes.filter(seen::add);
    }

    /** What has to be in a machine for a recipe: exactly its ingredients, in its order. */
    public static MachineInputs inputsOf(MachineRecipe recipe) {
        return new MachineInputs(recipe.inputs().stream().map(input -> input.item().copy()).toList(),
                recipe.fluidInputs().stream().map(FluidStack::copy).toList());
    }
}
