package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.recipe.ReferenceRecipes.Entry;
import gregtech.recipe.ReferenceRecipes.Recipe;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MortarRecipesTest {

    @Test
    void grindingMaterialsMatchesTheOriginal(MinecraftServer server) {
        List<Recipe> all = ReferenceRecipes.onDemand("mortar");
        Set<String> missingItems = new TreeSet<>();
        Set<String> differences = new TreeSet<>();
        for (Recipe expected : all) {
            Entry entry = expected.inputs().getFirst();
            if (entry.toStack().isEmpty()) {
                missingItems.add(entry.form() + entry.material());
                continue;
            }
            Optional<Recipe> actual = find(entry.toStack()).map(Recipe::of);
            if (!actual.equals(Optional.of(expected))) differences.add(expected + " but was " + actual);
        }
        assertEquals("", String.join("\n", differences.stream().limit(20).toList()));
        // Food and planks, which were items of their own.
        assertEquals(Set.of("ingotChocolate", "ingotFishCooked", "ingotFishRaw", "ingotMeatCooked", "ingotMeatRaw",
                "ingotSoylentGreen", "ingotTofu", "plateRainbowood", "plateWood", "plateWoodTreated"), missingItems);
        assertEquals(5747, all.size() - missingItems.size());
        assertEquals(List.of(), ReferenceRecipes.orderDependent("mortar"));
    }

    @Test
    void fixedRecipesMatchTheOriginalOrWaitForTheirItems(MinecraftServer server) {
        int compared = 0;
        Map<String, Integer> missing = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.fixed("mortar")) {
            JsonObject input = input(recipe);
            List<Optional<ItemStack>> outputs = outputs(recipe);
            if (OriginalItems.itemsFor(input).isEmpty()) {
                missing.merge(groupOf(input), 1, Integer::sum);
            } else if (outputs.stream().anyMatch(Optional::isEmpty)) {
                missing.merge("vanilla plants", 1, Integer::sum);
            } else {
                compared++;
                for (Item item : OriginalItems.itemsFor(input)) assertMatches(recipe, new ItemStack(item, 3));
            }
        }
        // Named in docs/PARITY.md.
        Growth.check(Map.of("bumblebee", 320, "food", 70, "plants", 51, "books", 31, "paper and other small items", 10,
                "vanilla plants", 12, "clay in the ground", 5), missing, 62, compared);
    }

    @Test
    void addsNoRecipesTheOriginalLacks(MinecraftServer server) {
        Set<Item> known = new HashSet<>();
        ReferenceRecipes.onDemand("mortar").forEach(recipe -> known.add(recipe.inputs().getFirst().toStack().getItem()));
        // Three kinds of planks are plates of wood in the export.
        for (int kind : new int[] {7, 9, 10}) known.addAll(OldItems.find("gregtech:gt.block.planks", kind));
        ReferenceRecipes.fixed("mortar").forEach(recipe -> known.addAll(OriginalItems.itemsFor(input(recipe))));

        List<Item> unknown = BuiltInRegistries.ITEM.stream()
                .filter(item -> !known.contains(item))
                .filter(item -> find(new ItemStack(item)).isPresent())
                .toList();
        assertEquals(List.of(), unknown);
    }

    private static void assertMatches(JsonObject expected, ItemStack input) {
        MachineRecipe actual = find(input).orElseThrow(() -> new AssertionError("Not found: " + expected));
        assertTrue(ItemStack.matches(input.copyWithCount(1), actual.inputs().getFirst().item()));
        List<Optional<ItemStack>> outputs = outputs(expected);
        assertEquals(outputs.size(), actual.outputs().size(), expected.toString());
        for (int i = 0; i < outputs.size(); i++) {
            RecipeOutput output = actual.outputs().get(i);
            assertTrue(ItemStack.matches(outputs.get(i).orElseThrow(), output.item()), expected + " but was " + actual);
            assertEquals(expected.getAsJsonArray("chances").get(i).getAsInt(), output.chance(), expected.toString());
        }
        assertEquals(expected.get("eut").getAsLong(), actual.energyPerTick(), expected.toString());
        assertEquals(expected.get("duration").getAsLong(), actual.duration(), expected.toString());
    }

    private static Optional<MachineRecipe> find(ItemStack input) {
        return MortarRecipes.MORTAR.find(null, List.of(input)); // No recipe depends on the world.
    }

    private static JsonObject input(JsonObject recipe) {
        return recipe.getAsJsonArray("inputs").get(0).getAsJsonObject();
    }

    private static List<Optional<ItemStack>> outputs(JsonObject recipe) {
        List<Optional<ItemStack>> outputs = new ArrayList<>();
        recipe.getAsJsonArray("outputs").forEach(output -> outputs.add(OriginalItems.stackFor(output.getAsJsonObject())));
        return outputs;
    }

    /** What kind of thing an item is that the port does not have yet. */
    private static String groupOf(JsonObject old) {
        String name = old.get("item").getAsString().replaceAll("gregtech:gt\\.(multiitem|block|meta)\\.", "");
        return switch (name.replaceAll("\\..*", "")) {
            case "flower", "leaves", "sapling", "lilypad" -> "plants";
            case "diggable" -> "clay in the ground";
            case "randomtools" -> "paper and other small items";
            default -> name;
        };
    }
}
