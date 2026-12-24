package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.energy.VoltageTier;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the recipes of electric components with the export, also those that still wait for circuits. */
@ExtendWith(EphemeralTestServerProvider.class)
class ComponentCraftingTest {
    private static final int FIRST_ID = 12000;
    private static final List<String> NAMES = List.of("Compact Electric Motor", "Compact Electric Pump", "Compact Electric Conveyor",
            "Compact Electric Piston", "Compact Robot Arm", "Compact Force Field Emitter", "Compact Signal Emitter", "Compact Sensor");
    private static final int KINDS = NAMES.size();
    private static final int IDS_PER_KIND = 20;
    private static final int TIERS = 10;
    private static final String CIRCUITS = "gt:circuit";
    private static final String TOOL = "craftingTool";
    /** Motors in ten tiers and two of them with a better magnet, pumps, conveyors and pistons. */
    private static final int WITHOUT_CIRCUITS = 12 + 3 * TIERS;
    /** Robot arms, force field emitters, signal emitters and sensors in seven tiers. */
    private static final int WITH_CIRCUITS = 4 * 7;
    private static final Map<String, MaterialToolItem> TOOLS =
            Map.of("screwdriver", GTTools.SCREWDRIVER.get(), "wrench", GTTools.WRENCH.get());

    /** One place in the grid. Circuits are compared by the name of their group, because there may be none yet. */
    private record Slot(Set<Item> items, int circuit) {
        private static final Slot EMPTY = new Slot(Set.of(), -1);
    }

    private final Map<String, Set<Item>> oreDictionary = new HashMap<>();

    @Test
    void everySlotTakesTheSameAsInTheOriginal(MinecraftServer server) {
        List<JsonObject> exported = exported();
        assertEquals(WITHOUT_CIRCUITS + WITH_CIRCUITS, exported.size());

        Map<Item, List<List<Slot>>> expected = new HashMap<>();
        for (JsonObject recipe : exported) {
            assertEquals(9, recipe.getAsJsonArray("inputs").size());
            assertEquals(1, recipe.getAsJsonObject("output").get("count").getAsInt());
            expected.computeIfAbsent(output(recipe), item -> new ArrayList<>()).add(originalSlots(recipe));
        }
        Map<Item, List<List<Slot>>> actual = new HashMap<>();
        Map<ResourceLocation, String> files = new HashMap<>();
        ComponentCrafting.addTo(files);
        files.values().stream().map(file -> JsonParser.parseString(file).getAsJsonObject()).forEach(recipe -> {
            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals(1, result.get("count").getAsInt());
            actual.computeIfAbsent(item(result.get("id")), item -> new ArrayList<>()).add(ourSlots(recipe));
        });

        assertEquals(expected.keySet(), actual.keySet());
        expected.forEach((item, recipes) -> {
            assertEquals(recipes.size(), actual.get(item).size(), item.toString());
            assertEquals(new HashSet<>(recipes), new HashSet<>(actual.get(item)), item.toString());
        });
    }

    /** With everything that fits into each slot, in a real crafting grid. */
    @Test
    void craftsWhatDoesNotTakeACircuit(MinecraftServer server) {
        Map<String, Integer> made = new TreeMap<>();
        Map<String, Integer> waiting = new TreeMap<>();
        for (JsonObject recipe : exported()) {
            Item expected = output(recipe);
            String kind = BuiltInRegistries.ITEM.getKey(expected).getPath().split("/")[1];
            List<Slot> slots = originalSlots(recipe);
            if (slots.stream().anyMatch(slot -> slot.circuit >= 0 && slot.items.isEmpty())) {
                waiting.merge(kind, 1, Integer::sum);
                continue;
            }
            int variants = slots.stream().mapToInt(slot -> slot.items.size()).max().orElseThrow();
            for (int variant = 0; variant < variants; variant++) {
                int number = variant;
                ItemStack[] grid = slots.stream().map(slot -> slot.items.isEmpty() ? ItemStack.EMPTY
                        : stack(List.copyOf(slot.items).get(number % slot.items.size()))).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, 3, 3, grid);
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " became " + result);
            }
            made.merge(kind, 1, Integer::sum);
        }
        Map<String, Integer> expected = new HashMap<>(Map.of("motor", 12, "pump", 10, "conveyor", 10, "piston", 10));
        Map<String, Integer> takeCircuits = Map.of("robot_arm", 7, "field_generator", 7, "emitter", 7, "sensor", 7);
        // Circuits come from somewhere else, so this is right with and without them.
        boolean hasCircuits = !circuits(CircuitTags.BEST_TIER).isEmpty();
        if (hasCircuits) expected.putAll(takeCircuits);
        assertEquals(expected, made);
        assertEquals(hasCircuits ? Map.of() : takeCircuits, waiting);
    }

    @Test
    void namesAndContentsAreThoseOfTheOriginal(MinecraftServer server) {
        List<GTTechnology.Entry> components = GTTechnology.entries().stream()
                .filter(entry -> entry.path().startsWith("component/")).toList();
        assertEquals(KINDS * TIERS, components.size());
        for (GTTechnology.Entry component : components) {
            int number = component.id() - FIRST_ID;
            String voltage = VoltageTier.nameOf(number % IDS_PER_KIND);
            // The loop at the start of the original's MultiItemTechnological. The export has no names of these items.
            assertEquals(NAMES.get(number / IDS_PER_KIND) + " (" + voltage + ")", component.name());
            assertTrue(component.path().endsWith("/" + voltage.toLowerCase(Locale.ROOT)), component.path());
            assertEquals("", component.tooltip());
            assertFalse(component.isHidden());
            ItemStack stack = GTTechnology.get(component.id()).toStack();
            assertFalse(ItemContents.of(stack).orElseThrow().isEmpty(), component.name());
        }
    }

    private static List<JsonObject> exported() {
        return ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && isComponent(recipe.getAsJsonObject("output")));
    }

    private static boolean isComponent(JsonObject stack) {
        if (!stack.get("item").getAsString().equals(OldItems.TECHNOLOGICAL)) return false;
        int id = stack.get("meta").getAsInt() - FIRST_ID;
        return id >= 0 && id < KINDS * IDS_PER_KIND;
    }

    private static Item output(JsonObject recipe) {
        return old(recipe.getAsJsonObject("output"));
    }

    private static Item old(JsonObject stack) {
        return OldItems.find(stack.get("item").getAsString(), stack.get("meta").getAsInt()).iterator().next();
    }

    private List<Slot> originalSlots(JsonObject recipe) {
        if (oreDictionary.isEmpty()) readOreDictionary();
        return ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).map(input -> {
            if (input.isJsonNull()) return Slot.EMPTY;
            JsonObject stack = input.getAsJsonObject();
            if (!stack.has("ore")) return new Slot(Set.of(old(stack)), -1);
            String name = stack.get("ore").getAsString();
            if (name.startsWith(CIRCUITS)) {
                int tier = Integer.parseInt(name.substring(CIRCUITS.length()));
                return new Slot(circuits(tier), tier);
            }
            if (name.startsWith(TOOL)) return new Slot(Set.of(TOOLS.get(name.substring(TOOL.length()).toLowerCase(Locale.ROOT))), -1);
            Set<Item> items = oreDictionary.get(name);
            assertTrue(items != null && !items.isEmpty(), "Nothing is " + name);
            return new Slot(items, -1);
        }).toList();
    }

    private void readOreDictionary() {
        MaterialCatalog catalog = MaterialCatalog.get();
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> oreDictionary.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(JsonElement::getAsJsonObject)
                        .filter(item -> item.has("prefix") && item.has("material"))
                        .flatMap(item -> MaterialItemLookup.find(catalog.form(item.get("prefix").getAsString()),
                                catalog.material(item.get("material").getAsString())).stream())
                        .collect(Collectors.toSet())));
    }

    private static List<Slot> ourSlots(JsonObject recipe) {
        JsonObject key = recipe.getAsJsonObject("key");
        List<Slot> slots = new ArrayList<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            row.getAsString().chars().forEach(letter -> slots.add(letter == ' ' ? Slot.EMPTY : ourSlot(key.get(String.valueOf((char) letter)))));
        }
        return slots;
    }

    private static Slot ourSlot(JsonElement ingredient) {
        if (ingredient.isJsonArray()) {
            Set<Item> items = new HashSet<>();
            ingredient.getAsJsonArray().forEach(part -> items.addAll(ourSlot(part).items));
            return new Slot(items, -1);
        }
        JsonObject single = ingredient.getAsJsonObject();
        if (single.has("item")) return new Slot(Set.of(item(single.get("item"))), -1);
        ResourceLocation tag = ResourceLocation.parse(single.get("tag").getAsString());
        for (int tier = 0; tier <= CircuitTags.BEST_TIER; tier++) {
            if (tag.equals(CircuitTags.atLeast(tier))) return new Slot(circuits(tier), tier);
        }
        // Several tools can do the work of a wrench. That is up to the tests of tools.
        for (Map.Entry<String, MaterialToolItem> tool : TOOLS.entrySet()) {
            if (tag.equals(GTTools.usableAs(tool.getKey()).location())) return new Slot(Set.of(tool.getValue()), -1);
        }
        return new Slot(itemsOf(tag), -1);
    }

    private static Set<Item> circuits(int tier) {
        return itemsOf(CircuitTags.atLeast(tier));
    }

    private static Set<Item> itemsOf(ResourceLocation tag) {
        Set<Item> items = new HashSet<>();
        BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tag)).forEach(item -> items.add(item.value()));
        return items;
    }

    private static Item item(JsonElement id) {
        ResourceLocation location = ResourceLocation.parse(id.getAsString());
        assertTrue(BuiltInRegistries.ITEM.containsKey(location), location + " does not exist");
        return BuiltInRegistries.ITEM.get(location);
    }

    private static ItemStack stack(Item item) {
        return item instanceof MaterialToolItem tool ? tool.create(ToolMaterials.of("Steel", "Wood")) : new ItemStack(item);
    }
}
