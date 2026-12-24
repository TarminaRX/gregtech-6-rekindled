package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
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
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Compares the recipes themselves with the exported ones instead of crafting with them, because circuits may not exist yet.
 * {@link CraftingRecipesTest} crafts everything that is possible.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class CanningCraftingTest {
    private static final Map<String, String> TOOLS = Map.of("craftingToolHardHammer", "hard_hammer", "craftingToolWrench", "wrench",
            "craftingToolScrewdriver", "screwdriver", "craftingToolWireCutter", "wire_cutter");
    private static final Map<Integer, String> COMPONENTS = Map.of(12021, "pump/lv", 12022, "pump/mv", 12023, "pump/hv", 12024, "pump/ev", 12025, "pump/iv",
            12061, "piston/lv", 12062, "piston/mv", 12063, "piston/hv", 12064, "piston/ev", 12065, "piston/iv");
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    private final Map<String, Set<String>> groups = new HashMap<>();

    @Test
    void recipesAreThoseOfTheOriginal(MinecraftServer server) {
        for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().matches(".*Any(Plastic|Carbon)"))) {
            groups.put(entry.get("name").getAsString(), ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(JsonElement::getAsJsonObject)
                    .filter(item -> item.has("prefix")).map(item -> "#" + tag(item.get("prefix").getAsString(), item.get("material").getAsString())).collect(Collectors.toSet()));
        }
        Map<ResourceLocation, String> files = new HashMap<>();
        CanningCrafting.addTo(files);

        Map<String, List<Set<String>>> expected = new TreeMap<>();
        Set<String> waiting = new TreeSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && recipe.get("type").getAsString().equals("shaped"))) {
            Set<Item> output = OldItems.find(recipe.getAsJsonObject("output").get("item").getAsString(), recipe.getAsJsonObject("output").get("meta").getAsInt());
            if (output.isEmpty()) continue;
            String path = BuiltInRegistries.ITEM.getKey(output.iterator().next()).getPath();
            if (!path.matches("(canning_machine|injector|electrolyzer|battery|battery_box|large_battery_box|battery_cell|laser_emitter)/.*")) continue;
            List<Set<String>> grid = grid(recipe.get("width").getAsInt(), ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(this::ingredient).toList());
            boolean isWaiting = grid.stream().flatMap(Set::stream).anyMatch(name -> !name.isEmpty() && !name.startsWith("#")
                    && !BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(name)));
            if (isWaiting) waiting.add(path);
            else expected.put(path, grid);
        }
        Map<String, List<Set<String>>> actual = new TreeMap<>();
        files.forEach((file, content) -> actual.put(file.getPath().replaceAll("^recipe/|\\.json$", ""), gridOf(JsonParser.parseString(content).getAsJsonObject())));
        for (String path : expected.keySet()) assertEquals(expected.get(path), actual.get(path), path);
        assertEquals(expected.keySet(), actual.keySet());
        // Batteries, boxes, cells, a tube and three machines in five tiers.
        assertEquals(25 + 14 + 5 + 1 + 3 * 5, expected.size() + waiting.size(), waiting.toString());
        waiting.forEach(path -> assertEquals(true, path.startsWith("canning_machine/") || path.startsWith("injector/"), path));

        // Every tag but those of circuits has something in it.
        actual.values().stream().flatMap(List::stream).flatMap(Set::stream).filter(name -> name.startsWith("#") && !name.contains("circuits/")).distinct().forEach(name ->
                assertFalse(BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(name.substring(1)))).isEmpty(), name));
    }

    /** What may lie in each of the nine places. Which corner a small recipe is in does not matter. */
    private static List<Set<String>> grid(int width, List<Set<String>> inputs) {
        List<Set<String>> grid = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            grid.add(inputs.get(i));
            if (i % width == width - 1) for (int column = width; column < 3; column++) grid.add(Set.of(""));
        }
        while (grid.size() < 9) grid.add(Set.of(""));
        return grid;
    }

    private static List<Set<String>> gridOf(JsonObject recipe) {
        List<Set<String>> inputs = new ArrayList<>();
        JsonArray rows = recipe.getAsJsonArray("pattern");
        for (JsonElement row : rows) {
            for (char letter : row.getAsString().toCharArray()) {
                if (letter == ' ') {
                    inputs.add(Set.of(""));
                    continue;
                }
                JsonElement ingredient = recipe.getAsJsonObject("key").get(String.valueOf(letter));
                JsonArray choices = ingredient.isJsonArray() ? ingredient.getAsJsonArray() : new JsonArray();
                if (!ingredient.isJsonArray()) choices.add(ingredient);
                inputs.add(ReferenceRecipes.stream(choices).map(JsonElement::getAsJsonObject)
                        .map(choice -> choice.has("tag") ? "#" + choice.get("tag").getAsString() : choice.get("item").getAsString()).collect(Collectors.toSet()));
            }
        }
        return grid(rows.get(0).getAsString().length(), inputs);
    }

    private Set<String> ingredient(JsonElement input) {
        if (input.isJsonNull()) return Set.of("");
        JsonObject stack = input.getAsJsonObject();
        if (!stack.has("ore")) {
            int meta = stack.get("meta").getAsInt();
            if (COMPONENTS.containsKey(meta)) return Set.of(GregTech.id("component/" + COMPONENTS.get(meta)).toString());
            return Set.of(BuiltInRegistries.ITEM.getKey(OldItems.find(stack.get("item").getAsString(), meta).iterator().next()).toString());
        }
        String name = stack.get("ore").getAsString();
        if (TOOLS.containsKey(name)) return Set.of("#" + GTTools.usableAs(TOOLS.get(name)).location());
        if (name.startsWith("gt:circuit")) return Set.of("#" + CircuitTags.atLeast(Integer.parseInt(name.substring("gt:circuit".length()))));
        if (name.equals("blockGlassColorless")) return Set.of("#c:glass_blocks/colorless");
        if (groups.containsKey(name)) return groups.get(name);
        MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> name.startsWith(candidate.name())).findFirst().orElseThrow(() -> new AssertionError(name));
        return Set.of("#" + tag(form.name(), name.substring(form.name().length())));
    }

    private static ResourceLocation tag(String form, String material) {
        return MaterialItemTags.tagOf(MaterialCatalog.get().form(form), material);
    }
}
