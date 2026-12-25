package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTPaper;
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
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the recipes of printers, scanners and analyzers with the exported ones. */
@ExtendWith(EphemeralTestServerProvider.class)
class ScannerCraftingTest {
    private static final Map<String, String> TAGS = Map.of("craftingToolWrench", "#" + GTTools.usableAs("wrench").location(),
            "craftingToolHardHammer", "#" + GTTools.usableAs("hard_hammer").location(), "treeSapling", "#minecraft:saplings");
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    @Test
    void recipesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        ScannerCrafting.addTo(files);
        Map<String, List<String>> expected = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && recipe.get("type").getAsString().equals("shaped"))) {
            JsonObject output = recipe.getAsJsonObject("output");
            Set<Item> machine = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt());
            if (machine.isEmpty()) continue;
            String path = BuiltInRegistries.ITEM.getKey(machine.iterator().next()).getPath();
            if (!path.matches("(printer|visual_scanner|plantalyzer|bumblelyzer)/.*")) continue;
            List<String> inputs = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(JsonElement::getAsJsonObject).map(ScannerCraftingTest::ingredient).toList();
            expected.put(path, inputs);
        }
        Map<String, List<String>> actual = new TreeMap<>();
        files.forEach((file, content) -> actual.put(file.getPath().replaceAll("^recipe/|\\.json$", ""), grid(JsonParser.parseString(content).getAsJsonObject())));
        assertEquals(expected, actual);
        assertEquals(20, expected.size());
        actual.values().stream().flatMap(List::stream).distinct().filter(name -> name.startsWith("#")).forEach(name ->
                assertFalse(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1)))).isEmpty(), name));
    }

    private static List<String> grid(JsonObject recipe) {
        List<String> inputs = new ArrayList<>();
        JsonArray rows = recipe.getAsJsonArray("pattern");
        for (JsonElement row : rows) {
            for (char letter : row.getAsString().toCharArray()) {
                JsonElement choice = recipe.getAsJsonObject("key").get(String.valueOf(letter));
                if (choice.isJsonArray()) {
                    // Only buckets of honey come in many kinds of wood.
                    assertEquals(Set.of("honey"), ReferenceRecipes.stream(choice.getAsJsonArray()).map(bucket -> bucket.toString().contains("honey") ? "honey" : bucket.toString()).collect(Collectors.toSet()));
                    inputs.add("honey");
                    continue;
                }
                JsonObject ingredient = choice.getAsJsonObject();
                inputs.add(ingredient.has("tag") ? "#" + ingredient.get("tag").getAsString() : ingredient.get("item").getAsString());
            }
        }
        return inputs;
    }

    private static String ingredient(JsonObject stack) {
        if (!stack.has("ore")) {
            return BuiltInRegistries.ITEM.getKey(OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).iterator().next()).toString();
        }
        String name = stack.get("ore").getAsString();
        if (name.equals("container1000honey")) return "honey";
        if (TAGS.containsKey(name)) return TAGS.get(name);
        if (name.startsWith("gt:circuit")) return "#" + CircuitTags.atLeast(Integer.parseInt(name.substring("gt:circuit".length())));
        MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> name.startsWith(candidate.name())).findFirst().orElseThrow(() -> new AssertionError(name));
        return "#" + MaterialItemTags.tagOf(form, name.substring(form.name().length()));
    }

    @Test
    void paperHasPicturesAndNames(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        PaperAssets.addTo(files);
        assertEquals(20, GTPaper.byId().size());
        GTPaper.byId().values().forEach(paper -> {
            ResourceLocation id = paper.item().getId();
            assertTrue(files.containsKey(id.withPrefix("models/item/").withSuffix(".json")), id.toString());
            assertNotNull(getClass().getResource("/assets/gregtech/textures/item/" + id.getPath() + ".png"), id.toString());
        });
        assertEquals("Light Blue Canvas", GTPaper.byId().get(7042).name());
    }
}
