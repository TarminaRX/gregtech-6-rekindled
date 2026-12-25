package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.storage.shelf.BookLook;
import gregtech.machine.storage.shelf.ShelfWood;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTMassStorage;
import gregtech.registry.OldItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class MassStorageResourcesTest {
    private static final Map<Character, String> TOOLS = Map.of('h', "HardHammer", 'w', "Wrench", 'd', "Screwdriver", 's', "Saw",
            'r', "SoftHammer", 'f', "File");
    private static final int LAST_TAPE = 12009;

    private static Map<ResourceLocation, String> files() {
        Map<ResourceLocation, String> files = new HashMap<>();
        MassStorageAssets.addTo(files);
        return files;
    }

    private static boolean exists(String path) {
        return MassStorageResourcesTest.class.getResource(path) != null;
    }

    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                        .filter(texture -> texture.startsWith("gregtech:"))
                        .map(texture -> "/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png")
                        .filter(path -> !exists(path)).forEach(missing::add);
            }
            Stream<JsonElement> models = json.has("variants") ? json.getAsJsonObject("variants").asMap().values().stream()
                    .map(variant -> variant.getAsJsonObject().get("model")) : Stream.ofNullable(json.get("parent"));
            models.map(model -> ResourceLocation.parse(model.getAsString())).filter(model -> model.getNamespace().equals(GregTech.MOD_ID))
                    .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                    .filter(model -> !exists("/assets/gregtech/models/" + model.getPath() + ".json")).forEach(model -> missing.add(model.toString()));
        });
        for (BookLook look : BookLook.values()) {
            for (boolean isBack : new boolean[] {true, false}) {
                ResourceLocation texture = ResourceLocation.parse(look.texture(isBack));
                if (look != BookLook.NONE && texture.getNamespace().equals(GregTech.MOD_ID) && !exists("/assets/gregtech/textures/" + texture.getPath() + ".png")) {
                    missing.add(texture.toString());
                }
            }
        }
        for (String picture : List.of("mass_storage/digit_0", "mass_storage/digit_9", "mass_storage/digit_percent", "mass_storage/duct_tape",
                "bottle_crate/top", "bottle_crate/sides", "bottle_crate/cap")) {
            assertTrue(exists("/assets/gregtech/textures/block/" + picture + ".png"), picture);
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    void everyStateHasOneModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = files();
        GTMassStorage.byId().values().forEach(block -> {
            Set<String> variants = JsonParser.parseString(files.get(block.getId().withPrefix("blockstates/").withSuffix(".json")))
                    .getAsJsonObject().getAsJsonObject("variants").keySet();
            assertEquals(block.get().getStateDefinition().getPossibleStates().size(), variants.size());
            block.get().getStateDefinition().getPossibleStates().forEach(state -> {
                String text = state.getValues().entrySet().stream().map(entry -> entry.getKey().getName() + "=" + entry.getValue().toString())
                        .sorted().collect(Collectors.joining(","));
                assertTrue(variants.contains(text), text + " is not in " + variants);
            });
        });
    }

    /** All that did something in the original are there. Hidden ones are for planks of other mods. */
    @Test
    void blocksAndNamesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = JsonParser.parseString(files().get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        Map<Integer, String> expected = new TreeMap<>();
        for (String type : List.of("MassStorageStandard", "MassStorageLogistics", "MassStorageBarrel", "MassStorageBox", "StorageInserter", "BookShelf", "BottleCrate")) {
            MachineDefinitions.ofClass("MultiTileEntity" + type, machine -> !machine.parameters().getBoolean("gt.hidden"))
                    .forEach(machine -> expected.put(machine.id(), machine.displayName()));
        }
        Map<Integer, String> actual = new TreeMap<>();
        GTMassStorage.byId().forEach((id, block) -> actual.put(id, names.get(block.get().getDescriptionId()).getAsString()));
        assertEquals(expected, actual);
        assertEquals(137 + 1 + 2 * 83, actual.size());
        GTMassStorage.tapesById().values().forEach(tape -> assertTrue(names.has(tape.get().getDescriptionId())));
    }

    @Test
    void everyBlockIsMinedAndDropsItself(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        MassStorageData.addTo(files);
        String tags = files.entrySet().stream().filter(file -> file.getKey().getPath().startsWith("tags/block/")
                && !file.getKey().getPath().contains("needs_")).map(Map.Entry::getValue).collect(Collectors.joining());
        GTMassStorage.byId().values().forEach(block -> {
            assertTrue(files.containsKey(block.getId().withPrefix("loot_table/blocks/").withSuffix(".json")));
            assertTrue(tags.contains("\"" + block.getId() + "\""), block.getId().toString());
            MachineDefinition machine = block.get() instanceof MachineBlock machineBlock ? machineBlock.definition() : GTMassStorage.STORAGE_INSERTER.get().definition();
            assertEquals(machine.stackSize(), block.get().asItem().getDefaultMaxStackSize());
        });
    }

    /** By their old numbers, so that it does not matter which items exist. */
    @Test
    void everyRecipeIsTheSameAsInTheOriginal(MinecraftServer server) {
        List<String> expected = new ArrayList<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", MassStorageResourcesTest::isOurs)) {
            JsonObject output = recipe.getAsJsonObject("output");
            assertEquals(1, output.get("count").getAsInt());
            String size = recipe.get("type").getAsString().equals("shaped") ? recipe.get("width") + "x" + recipe.get("height") : "";
            expected.add(output.get("meta") + " " + size + ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(MassStorageResourcesTest::textOf).toList());
        }
        List<String> actual = new ArrayList<>();
        for (MassStorageCrafting.Blueprint blueprint : MassStorageCrafting.blueprints()) {
            List<String> pattern = blueprint.pattern();
            String size = pattern.isEmpty() ? "" : pattern.getFirst().length() + "x" + pattern.size();
            List<String> grid = pattern.isEmpty() ? blueprint.loose().stream().map(MassStorageCrafting.Ingredient::original).toList()
                    : String.join("", pattern).chars().mapToObj(letter -> textOf((char) letter, blueprint)).toList();
            actual.add(blueprint.number() + " " + size + grid);
        }
        assertEquals(expected.stream().sorted().collect(Collectors.joining("\n")), actual.stream().sorted().collect(Collectors.joining("\n")));
        assertEquals(2 * 60 + 2 * 83 + 6 + 4 + 4 + 1 + 3 + 3, actual.size());
    }

    private static boolean isOurs(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        int number = output.get("meta").getAsInt();
        String item = output.get("item").getAsString();
        return item.equals(OldItems.MACHINES) && GTMassStorage.byId().containsKey(number)
                || item.equals(OldItems.SMALL_THINGS) && number >= 12000 && number <= LAST_TAPE;
    }

    private static String textOf(JsonElement ingredient) {
        if (ingredient.isJsonNull()) return "";
        JsonObject item = ingredient.getAsJsonObject();
        return item.has("ore") ? item.get("ore").getAsString() : item.get("item").getAsString() + ":" + item.get("meta").getAsInt();
    }

    private static String textOf(char letter, MassStorageCrafting.Blueprint blueprint) {
        if (letter == ' ') return "";
        return Character.isLowerCase(letter) ? "craftingTool" + TOOLS.get(letter) : blueprint.key().get(letter).original();
    }

    @Test
    void whatIsThereCanBeCrafted(MinecraftServer server) {
        Map<String, Integer> waiting = new TreeMap<>();
        int loaded = 0;
        for (MassStorageCrafting.Blueprint blueprint : MassStorageCrafting.blueprints()) {
            if (!blueprint.isPossible()) {
                String missing = Stream.concat(blueprint.key().values().stream(), blueprint.loose().stream())
                        .filter(ingredient -> ingredient.today().get().isEmpty()).map(MassStorageCrafting.Ingredient::original).findFirst().orElse("result");
                waiting.merge(missing.replaceAll("\\d+$|(screw|plate|casing.*)[A-Z].*", "$1"), 1, Integer::sum);
                continue;
            }
            var recipe = server.getRecipeManager().byKey(blueprint.id()).orElseThrow(() -> new AssertionError("Did not load: " + blueprint.id()));
            recipe.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).forEach(ingredient ->
                    assertTrue(ingredient.getItems().length > 0 && !ingredient.getItems()[0].is(Items.BARRIER), blueprint.id() + " needs something that does not exist"));
            loaded++;
        }
        GregTech.LOGGER.info("Mass storage: {} recipes, waiting: {}", loaded, waiting);
        Growth.atLeast(0, loaded, "recipes of mass storage and shelves");
    }

    @Test
    void woodsAreThoseWithPlanksInTheOriginal(MinecraftServer server) {
        assertEquals(23, ShelfWood.all().size());
        ShelfWood.all().values().stream().filter(wood -> wood.planks().startsWith("minecraft:")).forEach(wood ->
                assertEquals("minecraft:" + wood.name() + "_planks", wood.item().orElseThrow().toString()));
    }
}
