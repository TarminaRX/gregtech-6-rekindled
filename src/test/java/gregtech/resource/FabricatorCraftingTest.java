package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts every machine of {@link FabricatorCrafting} as the original does. */
@ExtendWith(EphemeralTestServerProvider.class)
class FabricatorCraftingTest {
    /** Quantum energizers, matter fabricators, the molecular scanner, matter replicators and nanoscale fabricators. */
    private static final Set<Integer> MACHINES = IntStream.concat(IntStream.concat(IntStream.rangeClosed(10121, 10125), IntStream.rangeClosed(20411, 20415)),
            IntStream.concat(IntStream.concat(IntStream.of(20423), IntStream.rangeClosed(20431, 20435)), IntStream.rangeClosed(20441, 20445))).boxed().collect(Collectors.toSet());

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        Set<Item> made = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", FabricatorCraftingTest::makesMachine)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Item expected = OldItems.find(OldItems.MACHINES, output.get("meta").getAsInt()).iterator().next();
            for (List<ItemStack> grid : grids(recipe).orElseThrow(() -> new AssertionError("An ingredient is missing: " + recipe))) {
                ItemStack result = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new));
                assertTrue(ItemStack.matches(new ItemStack(expected, output.get("count").getAsInt()), result), expected + " was " + result);
            }
            assertTrue(made.add(expected));
        }
        assertEquals(5 + 5 + 1 + 5 + 5, made.size());

        Map<ResourceLocation, String> files = new HashMap<>();
        FabricatorCrafting.addTo(files);
        assertEquals(made.size(), files.size());
    }

    private static boolean makesMachine(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        return output.get("item").getAsString().equals(OldItems.MACHINES) && MACHINES.contains(output.get("meta").getAsInt());
    }

    /** One grid for the first and one for the last item that each ingredient can be, or empty if one does not exist. */
    private static Optional<List<List<ItemStack>>> grids(JsonObject recipe) {
        List<ItemStack> first = new ArrayList<>();
        List<ItemStack> last = new ArrayList<>();
        for (JsonElement input : recipe.getAsJsonArray("inputs")) {
            List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
            if (choices.isEmpty()) return Optional.empty();
            first.add(choices.getFirst());
            last.add(choices.getLast());
        }
        return Optional.of(List.of(first, last));
    }

    private static final Map<String, List<ItemStack>> GROUPS = new HashMap<>();

    private static List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        if (GROUPS.isEmpty()) {
            ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> GROUPS.put(entry.get("name").getAsString(),
                    ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        }
        return GROUPS.getOrDefault(name, List.of());
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }

}
