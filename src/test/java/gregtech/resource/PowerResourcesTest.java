package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafting, names, states and drops of flux machines and of everything that {@link GTPowerItems} registers. */
@ExtendWith(EphemeralTestServerProvider.class)
class PowerResourcesTest {
    /** The filled cells come from a canning machine, chargers from T7 on and the ZPM from nowhere. */
    private static final int WITHOUT_RECIPE = 2 + 2 * 3 + 1;
    private static final Map<String, Integer> CIRCUITS = Map.of("gt:circuit0", 0, "gt:circuit1", 1, "gt:circuit2", 2, "gt:circuit3", 3, "gt:circuit4", 4, "gt:circuit5", 5, "gt:circuit6", 6);

    private final Map<String, List<ItemStack>> groups = new HashMap<>();
    private final Map<ResourceLocation, String> files = new HashMap<>();

    private static Stream<Block> blocks() {
        return Stream.of(GTFluxMachines.machines().map(block -> (Block) block.get()), GTPowerItems.machines().map(block -> (Block) block.get()),
                GTPowerItems.cells().map(cell -> cell.get().getBlock()), GTPowerItems.longDistanceWires().stream().map(wire -> (Block) wire.block().get())).flatMap(all -> all);
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        Set<Item> own = new HashSet<>();
        blocks().forEach(block -> own.add(block.asItem()));
        assertEquals(35 + 5 + 22 + 5 + 5 + 16, own.size());
        Set<Item> crafted = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> makesOneOf(recipe, own))) {
            Item expected = itemsFor(recipe.getAsJsonObject("output")).findFirst().orElseThrow().getItem();
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = new ArrayList<>();
                for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                    List<ItemStack> choices = choices(input.getAsJsonObject());
                    assertFalse(choices.isEmpty(), "Nothing for " + input);
                    grid.add(first ? choices.getFirst() : choices.getLast());
                }
                ItemStack result = Crafting.craft(server, recipe.get("width").getAsInt(), recipe.get("height").getAsInt(), grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            assertTrue(crafted.add(expected), "Two recipes for " + expected);
        }
        PowerCrafting.addTo(files);
        assertEquals(crafted.size(), files.size());
        assertEquals(own.size() - WITHOUT_RECIPE, crafted.size());
    }

    private static boolean makesOneOf(JsonObject recipe, Set<Item> items) {
        return recipe.has("output") && recipe.has("width") && recipe.getAsJsonObject("output").get("item").getAsString().startsWith("gregtech:")
                && itemsFor(recipe.getAsJsonObject("output")).anyMatch(stack -> items.contains(stack.getItem()));
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        if (name.equals("craftingToolWireCutter")) return List.of(GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Steel", "Wood")));
        if (CIRCUITS.containsKey(name)) {
            List<ItemStack> circuits = new ArrayList<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, CircuitTags.atLeast(CIRCUITS.get(name)))).forEach(item -> circuits.add(new ItemStack(item)));
            return circuits;
        }
        return groups.getOrDefault(name, List.of());
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }

    @Test
    void everyStateHasAModelAndEveryBlockAName(MinecraftServer server) {
        PowerAssets.addTo(files);
        JsonObject names = file(GregTech.id("lang/en_us"));
        blocks().forEach(block -> {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            JsonObject variants = file(id.withPrefix("blockstates/")).getAsJsonObject("variants");
            int states = block.getStateDefinition().getPossibleStates().size();
            // The colour shows how an engine is set, so all settings share a model.
            assertEquals(id.getPath().startsWith("flux_engine/") ? states / 32 : states, variants.size(), id.toString());
            assertTrue(files.containsKey(id.withPath(path -> "models/item/" + path + ".json")), id.toString());
            assertTrue(names.has(block.getDescriptionId()), id.toString());
        });
        assertEquals("Flux Dynamo (Lead)", names.get("block.gregtech.flux_dynamo.lead").getAsString());
        assertEquals("Zero-Point-Module (ZPM)", names.get("block.gregtech.zpm").getAsString());
        assertEquals("Long Distance Electric Wire (UV)", names.get("block.gregtech.long_distance_wire.graphene").getAsString());
        for (String tab : List.of("laser_absorbers", "crystal_chargers", "portable_power_cells", "zpm")) {
            assertTrue(names.has("itemGroup.gregtech." + tab));
            assertFalse(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().isEmpty(), tab);
        }
    }

    @Test
    void theRightToolsPickThemUp(MinecraftServer server) {
        blocks().forEach(block -> assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(ResourceKey.create(
                Registries.LOOT_TABLE, BuiltInRegistries.BLOCK.getKey(block).withPrefix("blocks/"))), block.toString()));
        ItemStack cutter = GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        GTPowerItems.longDistanceWires().forEach(wire -> {
            assertFalse(cutter.isCorrectToolForDrops(wire.block().get().defaultBlockState()), "Steel is too soft");
            assertTrue(GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Titanium", "Steel")).isCorrectToolForDrops(wire.block().get().defaultBlockState()));
            assertFalse(wrench.isCorrectToolForDrops(wire.block().get().defaultBlockState()));
        });
        assertTrue(wrench.isCorrectToolForDrops(GTFluxMachines.engines().getFirst().get().defaultBlockState()));
        assertTrue(wrench.isCorrectToolForDrops(GTPowerItems.crystalChargers().get(1).get().defaultBlockState()));
        GTPowerItems.cells().forEach(cell -> assertFalse(cell.get().getBlock().defaultBlockState().requiresCorrectToolForDrops()));
    }

    private JsonObject file(ResourceLocation path) {
        return JsonParser.parseString(files.get(path.withSuffix(".json"))).getAsJsonObject();
    }
}
