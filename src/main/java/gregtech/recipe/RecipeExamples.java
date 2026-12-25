package gregtech.recipe;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Helps sources list their recipes for {@link RecipeSource#examples}.
 *
 * <p>The default tries what a player would: every item the source takes on its own, every fluid it takes on its own, and
 * each such item with each such fluid. Items that do nothing on their own, such as a shape, a lens or a selector tag, are
 * then put next to every other item, as long as there are few of them.
 */
public final class RecipeExamples {
    /** Far more than any recipe asks for, and still less than a tank of the original can hold. */
    private static final int FULL_TANK = 1_000_000;
    /** More tools than this and trying each with every item would take too long; such a source lists its recipes itself. */
    private static final int MOST_COMPANIONS = 64;
    private static final int MOST_FLUIDS = 256;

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

    /** Full stacks of every item made of a material, whatever its form. */
    public static Map<Material, List<ItemStack>> itemsByMaterial() {
        Map<Material, List<ItemStack>> items = new HashMap<>();
        allItems().forEach(stack -> MaterialItemLookup.contentOf(stack)
                .ifPresent(content -> items.computeIfAbsent(content.material(), any -> new ArrayList<>()).add(stack)));
        return items;
    }

    public static List<ItemStack> selectorTags() {
        return GTSelectorTags.all().stream().map(tag -> new ItemStack(tag.get())).toList();
    }

    static Stream<MachineRecipe> byTrying(RecipeSource source, Level level) {
        return byTrying(inputs -> source.findAll(level, inputs), item -> source.accepts(level, item),
                source instanceof FluidRecipeSource ? fluid -> source.accepts(level, fluid) : fluid -> false);
    }

    static Stream<MachineRecipe> byTrying(CandidateSource source) {
        return byTrying(inputs -> source.candidates(inputs).stream().filter(inputs::areEnoughFor).toList(), source::accepts, source::accepts);
    }

    private static Stream<MachineRecipe> byTrying(Function<MachineInputs, List<MachineRecipe>> finder, Predicate<ItemStack> takesItem,
                                                  Predicate<FluidStack> takesFluid) {
        List<ItemStack> items = allItems().filter(quietly(takesItem)).toList();
        List<FluidStack> fluids = allFluids().filter(quietly(takesFluid)).toList();
        if (fluids.size() > MOST_FLUIDS) fluids = List.of();
        List<FluidStack> tanks = fluids;
        List<ItemStack> companions = new ArrayList<>();
        Stream<MachineRecipe> alone = items.stream().flatMap(item -> {
            List<MachineRecipe> found = new ArrayList<>(find(finder, List.of(item), List.of()));
            for (FluidStack fluid : tanks) found.addAll(find(finder, List.of(item), List.of(fluid)));
            if (found.isEmpty()) companions.add(item);
            return found.stream();
        });
        Stream<MachineRecipe> fluidsAlone = tanks.stream().flatMap(fluid -> find(finder, List.of(), List.of(fluid)).stream());
        // Only once the items on their own have been tried, so that the list of companions is complete.
        Stream<MachineRecipe> paired = Stream.of(companions).flatMap(found -> found.size() > MOST_COMPANIONS ? Stream.empty()
                : items.stream().flatMap(item -> found.stream().filter(companion -> companion != item).flatMap(companion -> {
                    List<MachineRecipe> recipes = new ArrayList<>(find(finder, List.of(item, companion), List.of()));
                    for (FluidStack fluid : tanks) recipes.addAll(find(finder, List.of(item, companion), List.of(fluid)));
                    return recipes.stream();
                })));
        return distinct(Stream.of(alone, fluidsAlone, paired).flatMap(Function.identity()));
    }

    /**
     * Puts everything that a source takes into one machine at once. That suits candidates made of several different
     * ingredients, which come up together, and whose amounts do not matter.
     */
    public static Stream<MachineRecipe> allAtOnce(CandidateSource source) {
        return source.candidates(new MachineInputs(allItems().filter(quietly(source::accepts)).toList(),
                allFluids().filter(quietly(source::accepts)).toList())).stream();
    }

    /** Tries each item with each of a few others, such as the shapes of an extruder. */
    public static Stream<MachineRecipe> pairedWith(RecipeSource source, Level level, List<ItemStack> companions) {
        return distinct(allItems().filter(quietly(item -> source.accepts(level, item))).flatMap(item -> companions.stream()
                .flatMap(companion -> find(inputs -> source.findAll(level, inputs), List.of(item, companion), List.of()).stream())));
    }

    private static List<MachineRecipe> find(Function<MachineInputs, List<MachineRecipe>> finder, List<ItemStack> items, List<FluidStack> fluids) {
        try {
            return finder.apply(new MachineInputs(items, fluids));
        } catch (RuntimeException e) {
            // A rule may not expect what no machine would ever give it, such as no item at all.
            GregTech.LOGGER.debug("No example for {} and {}", items, fluids, e);
            return List.of();
        }
    }

    private static <T> Predicate<T> quietly(Predicate<T> condition) {
        return value -> {
            try {
                return condition.test(value);
            } catch (RuntimeException e) {
                return false;
            }
        };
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
