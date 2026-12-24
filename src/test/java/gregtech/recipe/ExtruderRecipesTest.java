package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.recipe.ExtruderShape.Heat;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ExtruderRecipesTest {
    private static final String FILE = "recipes-on-demand/gt.recipe.extruder.json.gz";

    /** An input and a shape. There is never more than one recipe for them. */
    private record Pair(Item input, Item shape) {}

    /** Reads all of the exported recipes one after the other, so that they are never in memory together. */
    @Test
    void shapesWorkOnTheSameMaterialsAsInTheOriginal(MinecraftServer server) {
        Set<Pair> known = new HashSet<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> differences = new ArrayList<>();
        Map<String, Optional<Item>> items = new HashMap<>();
        int[] compared = {0};
        ReferenceRecipes.forEach(FILE, "recipes", recipe -> {
            if (compare(recipe, items, known, missing, differences)) compared[0]++;
        });
        assertEquals("", String.join("\n", differences.stream().limit(12).toList()), differences.size() + " of " + compared[0]);
        assertNothingElse(known);
        // The ingots are bars of meat, chocolate and the like, and the wires those for redstone.
        assertEquals(Map.of("storage blocks", 25_563, "wires", 286, "item pipes", 5273, "capcellcon", 3074, "ingot", 144), missing);
        assertEquals(289_769, compared[0]);
    }

    private static boolean compare(ReferenceRecipes.Raw recipe, Map<String, Optional<Item>> items, Set<Pair> known,
                                   Map<String, Integer> missing, List<String> differences) {
        List<ItemStack> inputs = new ArrayList<>();
        List<String> outputs = new ArrayList<>();
        for (ReferenceRecipes.RawStack stack : recipe.inputs()) {
            Optional<Item> item = itemFor(stack, items);
            if (item.isEmpty()) return isMissing(stack, missing);
            inputs.add(new ItemStack(item.get(), Math.max(1, stack.count())));
        }
        for (ReferenceRecipes.RawStack stack : recipe.outputs()) {
            Optional<Item> item = itemFor(stack, items);
            if (item.isEmpty()) return isMissing(stack, missing);
            outputs.add(stack.count() + " " + item.get());
        }
        known.add(new Pair(inputs.getFirst().getItem(), inputs.getLast().getItem()));
        Optional<MachineRecipe> actual = ExtruderRecipes.EXTRUDER.find(null, new MachineInputs(inputs, List.of()));
        boolean isSame = actual.isPresent() && actual.get().energyPerTick() == recipe.eut() && actual.get().duration() == recipe.duration()
                && ItemStack.matches(actual.get().inputs().getFirst().item(), inputs.getFirst()) && !actual.get().inputs().getFirst().isKept()
                && actual.get().inputs().getLast().item().is(inputs.getLast().getItem()) && actual.get().inputs().getLast().isKept()
                && actual.get().outputs().stream().allMatch(RecipeOutput::isCertain)
                && actual.get().outputs().stream().map(output -> output.item().getCount() + " " + output.item().getItem()).toList().equals(outputs);
        // Pressing a glass pane into a glass pane is the only recipe of the original that the port leaves out.
        boolean isPointless = inputs.getFirst().is(Items.GLASS_PANE) && outputs.equals(List.of("1 " + Items.GLASS_PANE));
        if (!isSame && !isPointless) differences.add(inputs + " to " + outputs + " " + recipe.eut() + "/" + recipe.duration() + " but was " + actual);
        return true;
    }

    private static boolean isMissing(ReferenceRecipes.RawStack stack, Map<String, Integer> missing) {
        String group = stack.prefix().startsWith("block") ? "storage blocks" : stack.prefix().startsWith("wireGt") ? "wires"
                : stack.prefix().startsWith("pipe") ? "item pipes" : stack.prefix();
        missing.merge(group, 1, Integer::sum);
        return false;
    }

    private static Optional<Item> itemFor(ReferenceRecipes.RawStack stack, Map<String, Optional<Item>> items) {
        return items.computeIfAbsent(stack.item() + ":" + stack.meta() + ":" + stack.prefix(), key -> {
            JsonObject json = new JsonObject();
            json.addProperty("item", stack.item());
            json.addProperty("meta", stack.meta());
            if (stack.prefix() != null) {
                json.addProperty("prefix", stack.prefix());
                json.addProperty("material", stack.material());
            }
            return OriginalItems.itemsFor(json).stream().findFirst();
        });
    }

    /** Tries every item with every shape. */
    private static void assertNothingElse(Set<Pair> known) {
        Set<Pair> fixed = new HashSet<>();
        for (var recipe : ReferenceRecipes.fixed("extruder")) {
            JsonObject shape = recipe.getAsJsonArray("inputs").get(1).getAsJsonObject();
            for (Item input : OriginalItems.itemsFor(recipe.getAsJsonArray("inputs").get(0).getAsJsonObject())) {
                OriginalItems.itemsFor(shape).forEach(item -> fixed.add(new Pair(input, item)));
            }
        }
        List<Pair> unknown = new ArrayList<>();
        List<ItemStack> shapes = GTExtruderShapes.all().values().stream()
                .flatMap(all -> all.values().stream()).map(shape -> shape.toStack()).toList();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) continue;
            ItemStack input = new ItemStack(item, 64);
            // Which shape it is makes no difference to items that are refused altogether, so a few are enough for them.
            boolean isAccepted = ExtruderRecipes.EXTRUDER.accepts(null, input);
            for (ItemStack shape : isAccepted ? shapes : shapes.subList(0, 3)) {
                Pair pair = new Pair(item, shape.getItem());
                if (known.contains(pair) || fixed.contains(pair)) continue;
                if (ExtruderRecipes.EXTRUDER.find(null, new MachineInputs(List.of(input, shape), List.of())).isPresent()) unknown.add(pair);
            }
        }
        assertEquals("", String.join("\n", unknown.stream().limit(12).map(Pair::toString).toList()), unknown.size() + " unknown recipes");
    }

    @Test
    void rocksAndGlassMatchAsWell(MinecraftServer server) {
        RecipeComparison comparison = RecipeComparison.of(ExtruderRecipes.EXTRUDER, stack -> {
            String name = RecipeComparison.shortName(stack);
            return name.startsWith("stone.prismarine") ? "prismarine" : name.startsWith("stone.") ? "bricks of rocks" : name;
        });
        int compared = comparison.assertSame();
        assertEquals(Map.of("multiitem.randomtools", 143, "prismarine", 104, "multiitem.food", 96, "bricks of rocks", 60,
                "multitileentity", 39), comparison.missing());
        assertEquals(1044, compared);
    }

    @Test
    void shapesHaveTheirOldNumbers(MinecraftServer server) {
        GTExtruderShapes.all().forEach((heat, shapes) -> shapes.forEach((shape, item) ->
                assertEquals(Set.of(item.get()), OldItems.find(OldItems.TECHNOLOGICAL, shape.originalId(heat)))));
    }

    @Test
    void ingredientsCanBeInAnySlotButHaveToBeEnough(MinecraftServer server) {
        ItemStack shape = GTExtruderShapes.all().get(Heat.HIGH).get(ExtruderShape.GEAR).toStack();
        ItemStack bronze = new ReferenceRecipes.Entry("ingot", "Bronze", 4).toStack();
        for (List<ItemStack> inputs : List.of(List.of(shape, bronze), List.of(bronze, shape))) {
            assertTrue(ExtruderRecipes.EXTRUDER.find(null, inputs).orElseThrow().outputs().getFirst().item()
                    .is(new ReferenceRecipes.Entry("gearGt", "Bronze", 1).toStack().getItem()));
        }
        assertTrue(ExtruderRecipes.EXTRUDER.find(null, List.of(shape, bronze.copyWithCount(3))).isEmpty());
        assertTrue(ExtruderRecipes.EXTRUDER.accepts(null, shape) && ExtruderRecipes.EXTRUDER.accepts(null, bronze));
        assertFalse(ExtruderRecipes.EXTRUDER.accepts(null, new ItemStack(Items.STICK)));
        assertTrue(MaterialItemLookup.contentOf(bronze).isPresent());
    }
}
