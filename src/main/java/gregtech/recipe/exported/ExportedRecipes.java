package gregtech.recipe.exported;

import com.google.common.base.Suppliers;
import com.google.gson.reflect.TypeToken;
import gregtech.GregTech;
import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.FluidRecipeSource;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeOutput;
import gregtech.recipe.exported.OldRecipe.OldFluid;
import gregtech.recipe.exported.OldRecipe.OldStack;
import gregtech.registry.GTFluids;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * The recipes that the original adds one by one, read from {@code reference/recipes}. It is meant for lists that follow
 * no rule; everything else should be a rule, because those also cover what is added later.
 *
 * <p>Recipes with items that the port does not have are left out and counted, so they turn up by themselves once
 * {@link OldItems} knows the item. A file also has to be named in build.gradle to be part of the mod.
 */
public final class ExportedRecipes implements FluidRecipeSource {
    private record OldRecipeMap(List<OldRecipe> recipes) {}

    /**
     * @param byIngredient each recipe once, under the item or fluid that the fewest recipes need. Looking at everything
     *                     that is in a machine therefore finds it, but hardly anything else
     * @param ingredients  all items and fluids that any recipe needs, and how many need them
     * @param size         how many recipes there are
     * @param missing      how many recipes were left out for the lack of an item, by its old name
     */
    private record Index(Map<Object, List<MachineRecipe>> byIngredient, Map<Object, Integer> ingredients,
                         int size, Map<String, Integer> missing) {}

    private final String map;
    private final Predicate<OldRecipe> isWanted;
    private final Supplier<Index> index = Suppliers.memoize(this::read);

    private ExportedRecipes(String map, Predicate<OldRecipe> isWanted) {
        this.map = map;
        this.isWanted = isWanted;
    }

    /** All recipes of a map. @param map full name in the original, such as {@code gt.recipe.press} */
    public static ExportedRecipes of(String map) {
        return new ExportedRecipes(map, recipe -> true);
    }

    /** Only some recipes of a map, because rules cover the others. */
    public static ExportedRecipes of(String map, Predicate<OldRecipe> isWanted) {
        return new ExportedRecipes(map, isWanted);
    }

    @Override
    public void prepare() {
        GregTech.LOGGER.debug("{} exported recipes for {}, and {} that wait for their items",
                size(), map, missing().values().stream().mapToInt(Integer::intValue).sum());
    }

    /** How many recipes there are. Those for "any colour" count once for each. */
    public int size() {
        return index.get().size;
    }

    /** How many recipes were left out for the lack of an item, by its old name. */
    public Map<String, Integer> missing() {
        return index.get().missing;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return candidates(inputs).filter(recipe -> isEnough(inputs, recipe)).findFirst();
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return candidates(inputs).filter(recipe -> isEnough(inputs, recipe)).toList();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return index.get().ingredients.containsKey(input.getItem());
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return index.get().ingredients.containsKey(input.getFluid());
    }

    private Stream<MachineRecipe> candidates(MachineInputs inputs) {
        Map<Object, List<MachineRecipe>> recipes = index.get().byIngredient;
        return Stream.<Object>concat(
                        inputs.items().stream().filter(stack -> !stack.isEmpty()).map(ItemStack::getItem),
                        inputs.fluids().stream().filter(stack -> !stack.isEmpty()).map(FluidStack::getFluid))
                .distinct().flatMap(ingredient -> recipes.getOrDefault(ingredient, List.of()).stream());
    }

    private static boolean isEnough(MachineInputs inputs, MachineRecipe recipe) {
        return recipe.inputs().stream().allMatch(input -> inputs.items().stream().anyMatch(input::isIn))
                && recipe.fluidInputs().stream().allMatch(needed -> inputs.fluids().stream().anyMatch(fluid ->
                        FluidStack.isSameFluidSameComponents(fluid, needed) && fluid.getAmount() >= needed.getAmount()));
    }

    // Reading

    private Index read() {
        List<MachineRecipe> recipes = new ArrayList<>();
        Map<String, Integer> missing = new TreeMap<>();
        for (OldRecipe old : ReferenceDataLoader.read(
                "recipes/" + map + ".json.gz", new TypeToken<OldRecipeMap>() {}).recipes()) {
            if (!old.enabled() || old.fake() || !isWanted.test(old)) continue;
            Optional<OldStack> unknown = Stream.concat(old.inputs().stream(), old.outputs().stream())
                    .filter(stack -> OldItems.find(stack).isEmpty()).findFirst();
            if (unknown.isPresent()) missing.merge(unknown.get().item(), 1, Integer::sum);
            else recipes.addAll(translate(old));
        }
        Map<Object, Integer> uses = new HashMap<>();
        recipes.forEach(recipe -> ingredients(recipe).forEach(ingredient -> uses.merge(ingredient, 1, Integer::sum)));
        Map<Object, List<MachineRecipe>> byIngredient = new HashMap<>();
        for (MachineRecipe recipe : recipes) {
            Object rarest = ingredients(recipe).min(Comparator.comparing(uses::get))
                    .orElseThrow(() -> new IllegalStateException("A recipe for " + map + " needs nothing: " + recipe));
            byIngredient.computeIfAbsent(rarest, any -> new ArrayList<>()).add(recipe);
        }
        return new Index(Map.copyOf(byIngredient), Map.copyOf(uses), recipes.size(), Collections.unmodifiableMap(missing));
    }

    private static Stream<Object> ingredients(MachineRecipe recipe) {
        return Stream.<Object>concat(recipe.inputs().stream().map(input -> input.item().getItem()),
                recipe.fluidInputs().stream().map(FluidStack::getFluid)).distinct();
    }

    /** One recipe for every combination of what the old items became. */
    private static List<MachineRecipe> translate(OldRecipe old) {
        List<List<RecipeInput>> combinations = List.of(List.of());
        for (OldStack input : old.inputs()) {
            List<List<RecipeInput>> longer = new ArrayList<>();
            for (List<RecipeInput> combination : combinations) {
                for (Item item : OldItems.find(input)) {
                    RecipeInput next = input.count() == 0 ? RecipeInput.kept(new ItemStack(item))
                            : RecipeInput.used(new ItemStack(item, input.count()));
                    longer.add(Stream.concat(combination.stream(), Stream.of(next)).toList());
                }
            }
            combinations = longer;
        }
        List<RecipeOutput> outputs = new ArrayList<>();
        for (int i = 0; i < old.outputs().size(); i++) {
            OldStack output = old.outputs().get(i);
            outputs.add(new RecipeOutput(new ItemStack(OldItems.find(output).getFirst(), output.count()), old.chances().get(i)));
        }
        return combinations.stream().map(inputs -> new MachineRecipe(inputs, outputs,
                fluids(old.fluidInputs()), fluids(old.fluidOutputs()), old.eut(), old.duration())).toList();
    }

    private static List<FluidStack> fluids(List<OldFluid> old) {
        return old.stream().map(fluid -> new FluidStack(fluidOf(fluid), fluid.amount())).toList();
    }

    private static Fluid fluidOf(OldFluid old) {
        return GTFluids.get(old.fluid());
    }
}
