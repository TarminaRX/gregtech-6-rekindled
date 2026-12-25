package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.OldItems;
import gregtech.resource.MultiblockCrafting.Blueprint;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the recipes of large machines and their parts with the export. */
@ExtendWith(EphemeralTestServerProvider.class)
class MultiblockCraftingTest {
    private static final Map<Character, String> TOOLS = Map.of('h', "HardHammer", 'w', "Wrench", 'd', "Screwdriver", 's', "Saw",
            'r', "SoftHammer", 'x', "WireCutter", 'y', "Chisel");
    /** 73 main blocks and 34 parts. The other eleven parts are dense walls. */
    private static final int ALL = 73 + 34;

    /** By their old numbers, so that it does not matter which items exist. */
    @Test
    void everyRecipeIsTheSameAsInTheOriginal(MinecraftServer server) {
        Map<Integer, List<String>> expected = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", MultiblockCraftingTest::isForLargeMachines)) {
            assertEquals(1, recipe.getAsJsonObject("output").get("count").getAsInt());
            List<String> grid = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(MultiblockCraftingTest::textOf)
                    .collect(Collectors.toList());
            grid.addFirst(recipe.get("width") + "x" + recipe.get("height"));
            assertNull(expected.put(recipe.getAsJsonObject("output").get("meta").getAsInt(), grid));
        }
        Map<Integer, List<String>> actual = new TreeMap<>();
        for (Blueprint blueprint : MultiblockCrafting.blueprints()) {
            String letters = String.join("", blueprint.pattern());
            List<String> grid = letters.chars().mapToObj(letter -> textOf((char) letter, blueprint)).collect(Collectors.toList());
            grid.addFirst(blueprint.pattern().getFirst().length() + "x" + blueprint.pattern().size());
            assertNull(actual.put(blueprint.result(), grid));
            // The game refuses recipes with letters that are not in the pattern.
            blueprint.key().keySet().forEach(letter -> assertTrue(letters.indexOf(letter) >= 0, blueprint.result() + " has no " + letter));
        }
        assertEquals(expected, actual);
        assertEquals(ALL, actual.size());
    }

    private static boolean isForLargeMachines(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        int number = output.get("meta").getAsInt();
        return output.get("item").getAsString().equals(OldItems.MACHINES) && number >= 17000 && number < 18300;
    }

    private static String textOf(JsonElement ingredient) {
        if (ingredient.isJsonNull()) return "";
        JsonObject item = ingredient.getAsJsonObject();
        return item.has("ore") ? item.get("ore").getAsString() : item.get("item").getAsString() + ":" + item.get("meta").getAsInt();
    }

    private static String textOf(char letter, Blueprint blueprint) {
        if (letter == ' ') return "";
        return Character.isLowerCase(letter) ? "craftingTool" + TOOLS.get(letter) : blueprint.key().get(letter).original();
    }

    /** Whatever does not exist yet has to be a block of a large machine, or one of these. */
    @Test
    void allOtherIngredientsExist(MinecraftServer server) {
        Set<String> missing = new HashSet<>();
        for (Blueprint blueprint : MultiblockCrafting.blueprints()) {
            blueprint.key().values().stream().filter(ingredient -> ingredient.today().get().isEmpty()).forEach(ingredient -> missing.add(ingredient.original()));
        }
        missing.removeIf(name -> name.matches(OldItems.MACHINES + ":1[78]\\d{3}"));
        Growth.checkMissing(Map.of("air vent", 1, "plateWoodTreated", 1, "storage blocks", 4), missing.stream().collect(Collectors.toMap(
                name -> name.startsWith("blockPlate") ? "storage blocks" : name.endsWith(":1022") ? "air vent" : name, name -> 1, Integer::sum)));
    }

    @Test
    void groupsAreThoseOfTheOriginal(MinecraftServer server) {
        for (JsonObject group : ReferenceRecipes.readMatching("oredict.json.gz", entry ->
                entry.get("name").getAsString().matches("gt:re-battery[1-4]|container1000water"))) {
            String name = group.get("name").getAsString();
            Set<Item> expected = ReferenceRecipes.stream(group.getAsJsonArray("items")).map(JsonElement::getAsJsonObject)
                    .flatMap(item -> OldItems.find(item.get("item").getAsString(), item.get("meta").getAsInt()).stream()).collect(Collectors.toSet());
            assertFalse(expected.isEmpty());
            assertEquals(expected, itemsOf(switch (name) {
                case "gt:re-battery1" -> "gregtech:batteries/lv";
                case "gt:re-battery2" -> "gregtech:batteries/mv";
                case "gt:re-battery3" -> "gregtech:batteries/hv";
                case "gt:re-battery4" -> "gregtech:batteries/ev";
                default -> MultiblockCrafting.WATER.toString();
            }), name);
        }
    }

    /** What is there already can be crafted in the game, and nothing else is in the files. */
    @Test
    void filesOnlyNameWhatExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        MultiblockCrafting.addTo(files);
        Set<ResourceLocation> written = files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).collect(Collectors.toSet());
        Set<ResourceLocation> loaded = new HashSet<>();
        for (ResourceLocation file : written) {
            ResourceLocation id = file.withPath(path -> path.substring("recipe/".length(), path.length() - ".json".length()));
            var recipe = server.getRecipeManager().byKey(id).orElseThrow(() -> new AssertionError("Did not load: " + id));
            recipe.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).forEach(ingredient -> {
                assertTrue(ingredient.getItems().length > 0 && !ingredient.getItems()[0].is(Items.BARRIER), id + " needs something that does not exist");
            });
            assertEquals(BuiltInRegistries.ITEM.get(id), recipe.value().getResultItem(server.registryAccess()).getItem());
            loaded.add(id);
        }
        long possible = MultiblockCrafting.blueprints().stream().filter(blueprint -> !OldItems.find(OldItems.MACHINES, blueprint.result()).isEmpty())
                .filter(blueprint -> blueprint.key().values().stream().allMatch(ingredient -> ingredient.today().get().isPresent())).count();
        assertEquals(possible, loaded.size());
        Growth.atLeast(0, loaded.size(), "recipes of large machines");
    }

    private static Set<Item> itemsOf(String tag) {
        Set<Item> items = new HashSet<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, ResourceLocation.parse(tag))).forEach(item -> items.add(item.value()));
        return items;
    }
}
