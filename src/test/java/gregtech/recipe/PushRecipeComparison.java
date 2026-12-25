package gregtech.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.block.OreKind;
import gregtech.registry.GTFluids;
import gregtech.registry.GTOreBlocks;
import gregtech.registry.GTRocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Compares all recipes of a machine with the exported ones: items, how many, whether they are kept, chances, fluids,
 * energy and duration.
 */
final class PushRecipeComparison {
    /** Contents of the slots and everything that comes out of it, as text, because item stacks cannot be compared. */
    private record Expected(List<ItemStack> slots, String result) {}

    private final RecipeMap map;
    /** How many recipes of the export match. */
    int matching;
    /** The others, by what kind of item is missing. */
    final Map<String, Integer> missing = new TreeMap<>();
    /** Everything that the original has a recipe for and the port has an item for. */
    final Set<Item> knownInputs = new HashSet<>();

    private PushRecipeComparison(RecipeMap map) {
        this.map = map;
    }

    /** Fails if a recipe is different, although all of its items exist. */
    static PushRecipeComparison of(RecipeMap map, List<JsonObject> exported) {
        PushRecipeComparison comparison = new PushRecipeComparison(map);
        List<String> differences = new ArrayList<>();
        exported.forEach(recipe -> comparison.compare(recipe, differences));
        assertEquals("", String.join("\n", differences.stream().limit(20).toList()), differences.size() + " differences");
        return comparison;
    }

    /** Everything that works alone in a machine although the original has no recipe for it. */
    List<Item> unknownInputs() {
        return BuiltInRegistries.ITEM.stream().filter(item -> !knownInputs.contains(item))
                .filter(item -> map.find(null, new MachineInputs(List.of(new ItemStack(item, 64)), List.of())).isPresent())
                .toList();
    }

    private void compare(JsonObject recipe, List<String> differences) {
        Optional<JsonObject> unknown = Stream.concat(objects(recipe, "inputs"), objects(recipe, "outputs"))
                .filter(stack -> itemsFor(stack).isEmpty()).findFirst();
        objects(recipe, "inputs").flatMap(input -> itemsFor(input).stream()).forEach(knownInputs::add);
        if (unknown.isPresent()) {
            missing.merge(groupOf(unknown.get()), 1, Integer::sum);
            // Empty if it is one of the inputs that is unknown.
            for (List<ItemStack> slots : slots(recipe)) {
                map.find(null, new MachineInputs(slots, List.of())).ifPresent(found ->
                        differences.add(recipe + "\n    should wait for its items, but was " + describe(found)));
            }
            return;
        }
        matching++;
        for (Expected expected : expectations(recipe)) {
            MachineInputs inputs = new MachineInputs(expected.slots, List.of());
            String actual = map.find(null, inputs).map(PushRecipeComparison::describe).orElse("nothing");
            if (!actual.equals(expected.result)) differences.add(expected.result + "\n    but was " + actual);
            for (ItemStack input : expected.slots) {
                if (!map.accepts(null, input.copyWithCount(1))) differences.add("Automation cannot insert " + input);
            }
        }
    }

    /** What kind of thing an old item is that the port does not have yet. */
    private static String groupOf(JsonObject old) {
        String name = old.get("item").getAsString().replaceAll("^\\w+:gt\\.", "").replaceAll("^(block|meta|multiitem)\\.", "");
        if (name.equals("multitileentity")) return old.has("prefix") ? "energy crystals" : "explosives";
        return switch (name.replaceAll("\\..*", "")) {
            case "stone" -> "other shapes of rocks";
            case "storage" -> "storage blocks";
            case "ore" -> "ores in other grounds";
            case "crystalores" -> "crystal ores";
            case "flower", "leaves", "sapling" -> "plants";
            case "diggable", "sands", "grass", "bale" -> "soil and bales";
            case "food" -> "food, crops and balls of clay";
            case "plantGtFiber" -> "explosives"; // Any fiber, as their fuse.
            case "randomtools" -> "small items";
            default -> name;
        };
    }

    /** Slots with one recipe's worth, once for every combination of what the old items became. */
    private static List<List<ItemStack>> slots(JsonObject recipe) {
        List<List<ItemStack>> combinations = List.of(List.of());
        for (JsonObject input : objects(recipe, "inputs").toList()) {
            combinations = combinations.stream().flatMap(before -> itemsFor(input).stream().map(item ->
                    Stream.concat(before.stream(), Stream.of(new ItemStack(item, Math.max(1, count(input))))).toList())).toList();
        }
        return combinations;
    }

    private static List<Expected> expectations(JsonObject recipe) {
        List<Integer> kept = objects(recipe, "inputs").map(PushRecipeComparison::count).toList();
        return slots(recipe).stream().map(slots -> {
            List<String> inputs = new ArrayList<>();
            for (int i = 0; i < slots.size(); i++) inputs.add(kept.get(i) == 0 ? "kept " + text(slots.get(i)) : text(slots.get(i)));
            List<String> outputs = new ArrayList<>();
            for (int i = 0; i < recipe.getAsJsonArray("outputs").size(); i++) {
                if (recipe.getAsJsonArray("outputs").get(i).isJsonNull()) continue;
                JsonObject output = recipe.getAsJsonArray("outputs").get(i).getAsJsonObject();
                outputs.add(text(new ItemStack(itemsFor(output).getFirst(), count(output)))
                        + "@" + recipe.getAsJsonArray("chances").get(i).getAsInt());
            }
            return new Expected(slots, describe(inputs, outputs, fluids(recipe, "fluidInputs"), fluids(recipe, "fluidOutputs"),
                    recipe.get("eut").getAsLong(), recipe.get("duration").getAsLong()));
        }).toList();
    }

    private static String describe(MachineRecipe recipe) {
        return describe(
                recipe.inputs().stream().map(input -> (input.isKept() ? "kept " : "") + text(input.item())).toList(),
                recipe.outputs().stream().map(output -> text(output.item()) + "@" + output.chance()).toList(),
                recipe.fluidInputs().stream().map(PushRecipeComparison::text).toList(),
                recipe.fluidOutputs().stream().map(PushRecipeComparison::text).toList(), recipe.energyPerTick(), recipe.duration());
    }

    /** The order of the inputs does not matter, but that of the outputs decides about their slots. */
    private static String describe(List<String> inputs, List<String> outputs, List<String> fluidInputs,
                                   List<String> fluidOutputs, long energyPerTick, long duration) {
        return inputs.stream().sorted().toList() + " + " + fluidInputs + " -> " + outputs + " + " + fluidOutputs
                + " with " + energyPerTick + " for " + duration;
    }

    /** All items of today for an old one. Ores were blocks for each ground, and rubble had the same recipes. */
    static List<Item> itemsFor(JsonObject old) {
        String form = old.has("prefix") ? old.get("prefix").getAsString() : "";
        if (!form.startsWith("ore") || form.equals("oreRaw")) return OriginalItems.itemsFor(old);
        if (old.get("item").getAsString().equals("gregtech:gt.block.crystalores")) return OriginalItems.itemsFor(old);
        // The export only names the ore of vanilla where there is one.
        Stream<Item> vanilla = old.get("item").getAsString().startsWith("minecraft:") ? OriginalItems.itemsFor(old).stream() : Stream.of();
        String material = old.get("material").getAsString();
        return Stream.of(vanilla,
                GTOreBlocks.all().entrySet().stream()
                        .filter(entry -> entry.getKey().kind() != OreKind.SMALL && entry.getKey().formName().equals(form))
                        .flatMap(entry -> entry.getValue().entrySet().stream())
                        .filter(entry -> entry.getKey().name().equals(material)).map(entry -> entry.getValue().asItem()),
                GTRocks.rockOres().entrySet().stream()
                        .filter(entry -> form.equals("oreDense") && entry.getKey().material().equals(material))
                        .map(entry -> entry.getValue().asItem())).flatMap(Function.identity()).toList();
    }

    /** Without empty places, which the outputs of four recipes have. */
    private static Stream<JsonObject> objects(JsonObject recipe, String key) {
        return ReferenceRecipes.stream(recipe.getAsJsonArray(key)).filter(entry -> !entry.isJsonNull()).map(JsonElement::getAsJsonObject);
    }

    private static List<String> fluids(JsonObject recipe, String key) {
        return objects(recipe, key).map(fluid -> text(new FluidStack(
                GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt()))).toList();
    }

    private static int count(JsonObject stack) {
        return stack.get("count").getAsInt();
    }

    private static String text(ItemStack stack) {
        return stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static String text(FluidStack stack) {
        return stack.getAmount() + " " + BuiltInRegistries.FLUID.getKey(stack.getFluid());
    }
}
