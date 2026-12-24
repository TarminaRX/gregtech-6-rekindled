package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.recipe.Crafting;
import gregtech.recipe.LaserLens;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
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
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Circuits, their tags, and everything that is crafted from them here, compared with the export. */
@ExtendWith(EphemeralTestServerProvider.class)
class CircuitCraftingTest {
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("craftingToolWireCutter", GTTools.WIRE_CUTTER.get(),
            "craftingToolScrewdriver", GTTools.SCREWDRIVER.get());
    /** Tubes of helium, helium-neon and CO2. */
    private static final Set<Integer> TUBES = Set.of(11001, 11006, 11008);
    private static final int WITH_TUBES = 4 + 1 + 5;
    /** Laser engravers and welders, solar panels, USB sticks and cables. */
    private static final int WITHOUT_TUBES = 2 * 5 + 2 + 2 * 4;

    @Test
    void circuitsAreFoundByTheirNumber(MinecraftServer server) {
        List<String> tiers = List.of("basic", "good", "advanced", "elite", "master", "ultimate");
        for (int tier = 1; tier <= tiers.size(); tier++) assertCircuit(30300 + tier, tiers.get(tier - 1));
        assertCircuit(30311, "magic");
        assertCircuit(30313, "enderium");
        assertCircuit(30315, "signalum");
        for (GTTechnology.Entry entry : GTTechnology.entries()) {
            assertNotNull(getClass().getResource("/assets/gregtech/textures/item/" + entry.path() + ".png"), entry.path());
        }
    }

    private static void assertCircuit(int number, String name) {
        assertEquals(Set.of(GTTechnology.get(number).get()), OldItems.find(OldItems.TECHNOLOGICAL, number));
        assertEquals("gregtech:circuit/" + name, GTTechnology.get(number).getId().toString());
    }

    @Test
    void everyTierTakesTheSameCircuitsAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> groups = ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().startsWith("gt:circuit"));
        assertEquals(CircuitTags.BEST_TIER + 1, groups.size());
        for (JsonObject group : groups) {
            int tier = Integer.parseInt(group.get("name").getAsString().substring("gt:circuit".length()));
            Set<Item> expected = ReferenceRecipes.stream(group.getAsJsonArray("items")).map(JsonElement::getAsJsonObject)
                    .flatMap(item -> OldItems.find(item.get("item").getAsString(), item.get("meta").getAsInt()).stream()).collect(Collectors.toSet());
            assertEquals(expected, itemsOf(CircuitTags.atLeast(tier)), "Tier " + tier);
        }
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        Set<Item> outputs = new HashSet<>();
        IntStream.of(10050, 10051, 10101, 10102, 10103, 10104, 10105, 20321, 20322, 20323, 20324, 20325, 20331, 20332, 20333, 20334, 20335)
                .forEach(id -> outputs.addAll(OldItems.find(OldItems.MACHINES, id)));
        IntStream.concat(IntStream.of(30500), IntStream.range(32000, 32100)).forEach(id -> outputs.addAll(OldItems.find(OldItems.TECHNOLOGICAL, id)));

        Set<Item> made = new HashSet<>();
        int waiting = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output"))) {
            JsonObject output = recipe.getAsJsonObject("output");
            Optional<Item> expected = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).stream()
                    .filter(outputs::contains).findFirst();
            if (expected.isEmpty()) continue;
            Optional<List<List<ItemStack>>> grids = grids(recipe);
            if (grids.isEmpty()) {
                waiting++;
                continue;
            }
            for (List<ItemStack> grid : grids.get()) {
                ItemStack result = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new));
                assertTrue(ItemStack.matches(new ItemStack(expected.get(), output.get("count").getAsInt()), result), expected.get() + " was " + result);
            }
            assertTrue(made.add(expected.get()));
        }
        assertEquals(TUBES.stream().allMatch(CircuitCraftingTest::exists) ? 0 : WITH_TUBES, waiting);
        assertEquals(WITH_TUBES + WITHOUT_TUBES - waiting, made.size());

        // The other way round: these recipes and no others, and nothing in them that does not exist.
        Map<ResourceLocation, String> files = new HashMap<>();
        CircuitCrafting.addTo(files);
        List<String> recipes = files.entrySet().stream().filter(file -> file.getKey().getPath().startsWith("recipe/")).map(Map.Entry::getValue).toList();
        assertEquals(made.size(), recipes.size());
        for (String recipe : recipes) JsonParser.parseString(recipe).getAsJsonObject().getAsJsonObject("key").asMap().values().forEach(CircuitCraftingTest::assertExists);
        for (LaserLens lens : LaserLens.values()) assertEquals(lens.items().collect(Collectors.toSet()), itemsOf(lens.tag()));
    }

    private static void assertExists(JsonElement ingredient) {
        if (ingredient.isJsonArray()) {
            ingredient.getAsJsonArray().forEach(CircuitCraftingTest::assertExists);
        } else if (ingredient.getAsJsonObject().has("tag")) {
            assertFalse(itemsOf(ResourceLocation.parse(ingredient.getAsJsonObject().get("tag").getAsString())).isEmpty(), ingredient.toString());
        } else {
            assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(ingredient.getAsJsonObject().get("item").getAsString())), ingredient.toString());
        }
    }

    private static boolean exists(int number) {
        return !OldItems.find(OldItems.TECHNOLOGICAL, number).isEmpty();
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
        if (TOOLS.containsKey(name)) return List.of(TOOLS.get(name).create(ToolMaterials.of("Steel", "Wood")));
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

    private static Set<Item> itemsOf(ResourceLocation tag) {
        Set<Item> items = new HashSet<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag)).forEach(item -> items.add(item.value()));
        items.remove(Items.AIR);
        return items;
    }
}
