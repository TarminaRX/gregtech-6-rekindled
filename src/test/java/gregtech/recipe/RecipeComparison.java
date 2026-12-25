package gregtech.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.registry.GTFluids;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares the recipes of a machine with the exported ones, in both directions: everything the original does and the port
 * has items for has to work the same, and nothing else may work at all.
 */
final class RecipeComparison {
    private static final int MOST_REPORTED = 12;
    /** The port knows what these are made of, so that they are not lost. */
    private static final Set<Item> NEWER_THAN_THE_ORIGINAL = Set.of(
            Items.AIR, Items.COPPER_INGOT, Items.COPPER_BLOCK, Items.IRON_NUGGET, Items.NETHERITE_INGOT);

    /** Everything about a recipe that matters, as text, so that differences are easy to read. */
    record Facts(List<String> inputs, List<String> fluidInputs, List<String> outputs, List<String> fluidOutputs,
                 long energyPerTick, long duration) {
        static Facts of(MachineRecipe recipe) {
            return new Facts(
                    recipe.inputs().stream().map(input -> (input.isKept() ? 0 : input.item().getCount()) + " " + input.item().getItem()).sorted().toList(),
                    recipe.fluidInputs().stream().map(Facts::text).sorted().toList(),
                    recipe.outputs().stream().map(output -> text(output.item()) + " " + output.chance()).toList(),
                    recipe.fluidOutputs().stream().map(Facts::text).toList(), recipe.energyPerTick(), recipe.duration());
        }

        private static String text(ItemStack stack) {
            return stack.getCount() + " " + stack.getItem();
        }

        private static String text(FluidStack fluid) {
            return fluid.getAmount() + " " + BuiltInRegistries.FLUID.getKey(fluid.getFluid());
        }

        List<List<String>> ingredients() {
            return List.of(inputs, fluidInputs);
        }
    }

    /** An exported recipe with items of the port, and what to put into the machine for it. */
    record Expected(Facts facts, MachineInputs inputs) {}

    private final RecipeMap map;
    private final Map<String, Integer> missing = new TreeMap<>();
    private final Set<Facts> known = new HashSet<>();
    /** What clashing recipes can be in other launches of the original, by their ingredients. */
    private final Map<List<List<String>>, Set<Facts>> variants = new HashMap<>();
    private final List<String> differences = new ArrayList<>();
    private int compared;

    private RecipeComparison(RecipeMap map) {
        this.map = map;
    }

    /**
     * Looks for every exported recipe.
     *
     * @param groupOf what to call an item that does not exist, by its old name
     */
    /**
     * If there is a recipe for one damage value and another one for all of them, each launch of the original chooses anew.
     * Those that the exporter tried do not show this for every item.
     */
    private void allowEitherOfRivals(JsonArray recipes) {
        Set<String> withAny = new HashSet<>();
        recipes.forEach(recipe -> forEachInput(recipe, input -> {
            if (input.get("meta").getAsInt() == OldItems.ANY_META) withAny.add(input.get("item").getAsString());
        }));
        for (JsonElement recipe : recipes) {
            boolean[] hasRival = {false};
            forEachInput(recipe, input -> hasRival[0] |= withAny.contains(input.get("item").getAsString()));
            if (hasRival[0]) convert(recipe.getAsJsonObject()).forEach(expected ->
                    variants.computeIfAbsent(expected.facts.ingredients(), key -> new HashSet<>()).add(expected.facts));
        }
    }

    private static void forEachInput(JsonElement recipe, Consumer<JsonObject> action) {
        recipe.getAsJsonObject().getAsJsonArray("inputs").forEach(input -> {
            if (!input.isJsonNull() && input.getAsJsonObject().has("item")) action.accept(input.getAsJsonObject());
        });
    }

    static RecipeComparison of(RecipeMap map, Function<JsonObject, String> groupOf) {
        RecipeComparison comparison = new RecipeComparison(map);
        String file = "recipes/" + map.settings().name() + ".json.gz";
        ReferenceRecipes.stream(ReferenceRecipes.read("order-dependent.json").getAsJsonArray()).map(JsonElement::getAsJsonObject)
                .filter(entry -> entry.get("file").getAsString().equals(file))
                .flatMap(entry -> comparison.convert(entry.getAsJsonObject("record")).stream())
                .forEach(expected -> comparison.variants.computeIfAbsent(expected.facts.ingredients(), key -> new HashSet<>()).add(expected.facts));
        comparison.allowEitherOfRivals(ReferenceRecipes.read(file).getAsJsonObject().getAsJsonArray("recipes"));
        for (JsonElement recipe : ReferenceRecipes.read(file).getAsJsonObject().getAsJsonArray("recipes")) {
            comparison.compare(recipe.getAsJsonObject(), groupOf);
        }
        return comparison;
    }

    /** Also looks for the recipes that the original makes when they are needed. */
    static RecipeComparison withRules(RecipeMap map, Function<JsonObject, String> groupOf) {
        RecipeComparison comparison = of(map, groupOf);
        ReferenceRecipes.fromRules(map.name()).forEach(recipe -> comparison.compare(recipe, groupOf));
        return comparison;
    }

    void compare(JsonObject recipe, Function<JsonObject, String> groupOf) {
        List<Expected> expected = convert(recipe);
        if (expected.isEmpty()) {
            missing.merge(groupOf.apply(firstMissing(recipe)), 1, Integer::sum);
            return;
        }
        compared++;
        for (Expected one : expected) {
            known.add(one.facts);
            Set<Facts> allowed = variants.getOrDefault(one.facts.ingredients(), Set.of(one.facts));
            Optional<Facts> actual = map.find(null, one.inputs).map(Facts::of); // No recipe depends on the world.
            if (actual.isEmpty() || !allowed.contains(actual.get()) && !actual.get().equals(one.facts)) {
                differences.add(one.facts + "\n    but was " + actual.map(Facts::toString).orElse("nothing"));
            }
        }
    }

    /** One for each item that an old one has become, or none at all if something is missing. */
    private List<Expected> convert(JsonObject recipe) {
        List<Integer> chances = ReferenceRecipes.stream(recipe.getAsJsonArray("chances")).map(JsonElement::getAsInt).toList();
        List<RecipeOutput> outputs = new ArrayList<>();
        JsonArray oldOutputs = recipe.getAsJsonArray("outputs");
        for (int i = 0; i < oldOutputs.size(); i++) {
            if (oldOutputs.get(i).isJsonNull()) continue;
            Optional<ItemStack> output = OriginalItems.stackFor(oldOutputs.get(i).getAsJsonObject());
            if (output.isEmpty()) return List.of();
            outputs.add(new RecipeOutput(output.get(), chances.get(i)));
        }
        List<List<RecipeInput>> combinations = List.of(List.of());
        for (JsonElement old : recipe.getAsJsonArray("inputs")) {
            int count = old.getAsJsonObject().get("count").getAsInt();
            List<Item> items = PushRecipeComparison.itemsFor(old.getAsJsonObject());
            combinations = combinations.stream().flatMap(combination -> items.stream().map(item -> Stream.concat(combination.stream(),
                    Stream.of(count == 0 ? RecipeInput.kept(new ItemStack(item)) : RecipeInput.used(new ItemStack(item, count)))).toList())).toList();
        }
        return combinations.stream().map(inputs -> new MachineRecipe(inputs, outputs, fluids(recipe, "fluidInputs"), fluids(recipe, "fluidOutputs"),
                        recipe.get("eut").getAsLong(), recipe.get("duration").getAsLong()))
                .map(converted -> new Expected(Facts.of(converted), new MachineInputs(
                        converted.inputs().stream().map(RecipeInput::item).toList(), converted.fluidInputs())))
                .toList();
    }

    private static List<FluidStack> fluids(JsonObject recipe, String key) {
        return ReferenceRecipes.stream(recipe.getAsJsonArray(key)).map(JsonElement::getAsJsonObject)
                .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList();
    }

    private static JsonObject firstMissing(JsonObject recipe) {
        return Stream.of("inputs", "outputs").flatMap(side -> ReferenceRecipes.stream(recipe.getAsJsonArray(side)))
                .filter(stack -> !stack.isJsonNull()).map(JsonElement::getAsJsonObject)
                .filter(stack -> PushRecipeComparison.itemsFor(stack).isEmpty()).findFirst().orElseThrow();
    }

    /** Fails if anything was different. Returns how many exported recipes were compared. */
    int assertSame() {
        assertEquals("", String.join("\n", differences.stream().limit(MOST_REPORTED).toList()), differences.size() + " of " + compared + " differ");
        return compared;
    }

    /** How many recipes wait for their items, by group. */
    Map<String, Integer> missing() {
        return missing;
    }

    /**
     * Tries everything the machine accepts, alone and together with every fluid it accepts, and fails if that gives a
     * recipe the original does not have.
     *
     * @param together items that are always in the machine as well, such as an extruder shape
     */
    void assertNothingElse(ItemStack... together) {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> !NEWER_THAN_THE_ORIGINAL.contains(item)).toList();
        List<Fluid> fluids = BuiltInRegistries.FLUID.stream().filter(fluid -> map.accepts(null, new FluidStack(fluid, 1)))
                .filter(fluid -> GTFluids.definitionOf(fluid).isPresent() && fluid.defaultFluidState().isSource()).toList();
        Set<String> unknown = new LinkedHashSet<>();
        for (Item item : items) {
            List<ItemStack> stacks = Stream.concat(Stream.of(new ItemStack(item, 64)), Stream.of(together)).toList();
            check(new MachineInputs(stacks, List.of()), unknown);
            if (!map.accepts(null, new ItemStack(item))) continue;
            for (Fluid fluid : fluids) check(new MachineInputs(stacks, withPartners(fluid)), unknown);
        }
        for (Fluid fluid : fluids) check(new MachineInputs(List.of(), withPartners(fluid)), unknown);
        assertEquals("", String.join("\n", unknown.stream().limit(MOST_REPORTED).toList()), unknown.size() + " unknown recipes");
    }

    /** A machine with two input tanks also gets steam or hydrogen, which all of its recipes need. */
    private List<FluidStack> withPartners(Fluid fluid) {
        List<FluidStack> fluids = new ArrayList<>(List.of(new FluidStack(fluid, 1_000_000)));
        if (map.settings().fluidInputSlots() == 2) {
            for (String partner : List.of("steam", "hydrogen")) if (!GTFluids.get(partner).isSame(fluid)) fluids.add(new FluidStack(GTFluids.get(partner), 1_000_000));
        }
        return fluids;
    }

    /** Whether everything that works with these inputs is in the export. */
    void assertKnown(MachineInputs inputs) {
        Set<String> unknown = new LinkedHashSet<>();
        check(inputs, unknown);
        assertEquals(Set.of(), unknown);
    }

    private void check(MachineInputs inputs, Set<String> unknown) {
        for (MachineRecipe recipe : map.findAll(null, inputs)) {
            Facts facts = Facts.of(recipe);
            boolean isKnown = known.contains(facts) || variants.getOrDefault(facts.ingredients(), Set.of()).contains(facts);
            if (!isKnown) unknown.add(facts.toString());
        }
    }

    /** The last part of an old name, for grouping what is missing. */
    static String shortName(JsonObject stack) {
        return stack.get("item").getAsString().replaceAll("^[^:]*:(gt\\.)?", "");
    }
}
