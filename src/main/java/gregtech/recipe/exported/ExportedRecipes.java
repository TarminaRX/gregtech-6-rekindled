package gregtech.recipe.exported;

import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.ReferenceDataLoader;
import gregtech.recipe.CandidateSource;
import gregtech.recipe.FluidRecipeSource;
import gregtech.recipe.IndexedRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeOutput;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The recipes of a machine that follow no rule, straight from the exported data.
 *
 * <p>Use this for what is a plain list in the original as well. If the original has a loop, write a
 * {@link gregtech.recipe.RecipeSource} with the same rule and leave those recipes out with a filter.
 *
 * <p>Recipes with an item that the port does not have yet are skipped and counted. They appear by themselves once
 * {@link OldItems} or {@link MaterialItemLookup} knows the item. An unknown fluid or material stops the game, because all
 * of those exist.
 *
 * <p>The file has to be listed in build.gradle. It is read when the first recipe is needed, or in {@link #prepare}, because
 * items have to be registered first.
 */
public final class ExportedRecipes implements FluidRecipeSource, CandidateSource {
    private record Loaded(IndexedRecipes recipes, Map<String, Integer> skipped) {}

    private final String file;
    private final Predicate<ExportedRecipe> filter;
    private volatile Loaded loaded;

    private ExportedRecipes(String file, Predicate<ExportedRecipe> filter) {
        this.file = file;
        this.filter = filter;
    }

    /** @param map name in the original, such as {@code gt.recipe.distillery} */
    public static ExportedRecipes of(String map) {
        return of(map, recipe -> true);
    }

    /** @param filter which recipes to use. The others are neither loaded nor counted */
    public static ExportedRecipes of(String map, Predicate<ExportedRecipe> filter) {
        return new ExportedRecipes("recipes/" + map + ".json.gz", filter);
    }

    /** For machines that have no other recipes than the exported ones. */
    public static RecipeMap map(String name) {
        return RecipeMap.of(name, List.of(of(name)));
    }

    @Override
    public void prepare() {
        loaded();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return loaded().recipes.find(level, inputs);
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return loaded().recipes.findAll(level, inputs);
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        return loaded().recipes.candidates(inputs);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return accepts(input);
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return accepts(input);
    }

    @Override
    public boolean accepts(ItemStack input) {
        return loaded().recipes.accepts(input);
    }

    @Override
    public boolean accepts(FluidStack input) {
        return loaded().recipes.accepts(input);
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return recipes().stream();
    }

    /** All of them. One that takes any colour of wool, for example, is in here for each of them. */
    public List<MachineRecipe> recipes() {
        return loaded().recipes.recipes();
    }

    /** How many recipes were left out, by the old name of the first item that is missing. */
    public Map<String, Integer> skipped() {
        return loaded().skipped;
    }

    private Loaded loaded() {
        Loaded result = loaded;
        if (result != null) return result;
        synchronized (this) {
            if (loaded == null) loaded = read();
            return loaded;
        }
    }

    private Loaded read() {
        List<MachineRecipe> recipes = new ArrayList<>();
        Map<String, Integer> skipped = new TreeMap<>();
        ReferenceDataLoader.readEach(file, "recipes", ExportedRecipe.class, exported -> {
            if (!exported.enabled() || exported.fake() || !filter.test(exported)) return;
            Optional<ExportedRecipe.Stack> missing = firstMissing(exported);
            if (missing.isPresent()) skipped.merge(missing.get().item(), 1, Integer::sum);
            else recipes.addAll(convert(exported));
        });
        GregTech.LOGGER.debug("Read {} recipes from {} and skipped {} without items",
                recipes.size(), file, skipped.values().stream().mapToInt(Integer::intValue).sum());
        return new Loaded(new IndexedRecipes(recipes), Map.copyOf(skipped));
    }

    private static Optional<ExportedRecipe.Stack> firstMissing(ExportedRecipe recipe) {
        for (List<ExportedRecipe.Stack> stacks : List.of(recipe.inputs(), recipe.outputs())) {
            for (ExportedRecipe.Stack stack : stacks) if (stack != null && itemsFor(stack).isEmpty()) return Optional.of(stack);
        }
        return Optional.empty();
    }

    /** One recipe for every combination of items that the old ones have become. */
    private static List<MachineRecipe> convert(ExportedRecipe recipe) {
        List<RecipeOutput> outputs = new ArrayList<>();
        for (int i = 0; i < recipe.outputs().size(); i++) {
            ExportedRecipe.Stack output = recipe.outputs().get(i);
            if (output == null) continue;
            Item item = itemsFor(output).iterator().next();
            ItemStack stack = new ItemStack(item, output.count());
            output.customName().ifPresent(name -> stack.set(DataComponents.CUSTOM_NAME, Component.literal(name)));
            outputs.add(new RecipeOutput(stack, recipe.chances().get(i)));
        }
        List<FluidStack> fluidInputs = fluids(recipe.fluidInputs());
        List<FluidStack> fluidOutputs = fluids(recipe.fluidOutputs());

        List<List<RecipeInput>> combinations = List.of(List.of());
        for (ExportedRecipe.Stack input : recipe.inputs()) {
            List<List<RecipeInput>> longer = new ArrayList<>();
            for (List<RecipeInput> combination : combinations) {
                for (Item item : itemsFor(input)) {
                    List<RecipeInput> inputs = new ArrayList<>(combination);
                    inputs.add(input.count() == 0 ? RecipeInput.kept(new ItemStack(item)) : RecipeInput.used(new ItemStack(item, input.count())));
                    longer.add(inputs);
                }
            }
            combinations = longer;
        }
        return combinations.stream().map(inputs -> new MachineRecipe(
                inputs, outputs, fluidInputs, fluidOutputs, recipe.eut(), recipe.duration())).toList();
    }

    /** The items that an old one has become, by its name or else by its form and material. Empty if the port has none yet. */
    public static Collection<Item> itemsFor(ExportedRecipe.Stack stack) {
        Collection<Item> items = OldItems.find(stack.item(), stack.meta());
        if (!items.isEmpty() || stack.prefix() == null) return items;
        MaterialCatalog catalog = MaterialCatalog.get();
        return MaterialItemLookup.find(catalog.form(stack.prefix()), catalog.material(stack.material())).stream().toList();
    }

    private static List<FluidStack> fluids(List<ExportedRecipe.Fluid> fluids) {
        return fluids.stream().map(fluid -> new FluidStack(GTFluids.get(fluid.fluid()), fluid.amount())).toList();
    }
}
