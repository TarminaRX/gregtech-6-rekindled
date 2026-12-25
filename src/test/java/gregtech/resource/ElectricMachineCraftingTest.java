package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Compares every place in the recipes of these machines with the export. {@link CraftingRecipesTest} crafts with them. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricMachineCraftingTest {
    private static final int MACHINES = 5 * 5;
    private static final int BLADES = 8;
    private static final int FIRST_BLADES = 10900;
    private static final Map<String, String> TOOLS = Map.of("HardHammer", "hard_hammer", "Wrench", "wrench", "WireCutter", "wire_cutter",
            "File", "file", "Saw", "saw");
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    @Test
    void recipesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<String, List<String>> expected = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && recipe.get("type").getAsString().equals("shaped"))) {
            JsonObject output = recipe.getAsJsonObject("output");
            Set<Item> made = Set.copyOf(OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()));
            if (made.isEmpty()) continue;
            String path = BuiltInRegistries.ITEM.getKey(made.iterator().next()).getPath();
            if (!path.matches("(electric_mixer|electric_loom|electric_sifter|slicer|lightning_processor|slicer_blades)/.*")) continue;
            assertEquals(1, output.get("count").getAsInt());
            assertEquals(3, recipe.get("width").getAsInt());
            assertEquals(null, expected.put(path, ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(ElectricMachineCraftingTest::ingredient).toList()));
        }

        Map<ResourceLocation, String> files = new HashMap<>();
        ElectricMachineCrafting.addTo(files);
        Map<String, List<String>> actual = new TreeMap<>();
        files.forEach((file, content) -> {
            JsonObject recipe = JsonParser.parseString(content).getAsJsonObject();
            assertEquals(1, recipe.getAsJsonObject("result").get("count").getAsInt());
            actual.put(ResourceLocation.parse(recipe.getAsJsonObject("result").get("id").getAsString()).getPath(), gridOf(recipe));
        });
        expected.forEach((path, grid) -> assertEquals(grid, actual.get(path), path));
        assertEquals(expected.keySet(), actual.keySet());
        // Blades are registered elsewhere, so this is right with and without them.
        assertEquals(MACHINES + (OldItems.find(OldItems.TECHNOLOGICAL, FIRST_BLADES).isEmpty() ? 0 : BLADES), actual.size());

        actual.values().stream().flatMap(List::stream).distinct().filter(name -> !name.isEmpty()).forEach(name -> {
            if (!name.startsWith("#")) assertEquals(true, BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(name)), name);
            else assertFalse(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1)))).isEmpty(), name);
        });
    }

    private static List<String> gridOf(JsonObject recipe) {
        List<String> grid = new ArrayList<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            for (char letter : row.getAsString().toCharArray()) {
                if (letter == ' ') {
                    grid.add("");
                    continue;
                }
                JsonObject ingredient = recipe.getAsJsonObject("key").getAsJsonObject(String.valueOf(letter));
                grid.add(ingredient.has("tag") ? "#" + ingredient.get("tag").getAsString() : ingredient.get("item").getAsString());
            }
        }
        return grid;
    }

    private static String ingredient(JsonElement input) {
        if (input.isJsonNull()) return "";
        JsonObject stack = input.getAsJsonObject();
        if (!stack.has("ore")) {
            return BuiltInRegistries.ITEM.getKey(OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).iterator().next()).toString();
        }
        String name = stack.get("ore").getAsString();
        if (name.startsWith("craftingTool")) return "#" + GTTools.usableAs(TOOLS.get(name.substring("craftingTool".length()))).location();
        if (name.startsWith("gt:circuit")) return "#" + CircuitTags.atLeast(Integer.parseInt(name.substring("gt:circuit".length())));
        MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> name.startsWith(candidate.name())).findFirst().orElseThrow(() -> new AssertionError(name));
        return "#" + MaterialItemTags.tagOf(form, name.substring(form.name().length()));
    }
}
