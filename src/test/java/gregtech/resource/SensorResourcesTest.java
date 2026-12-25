package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.sensor.SensorType;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTComputers;
import gregtech.registry.GTSensors;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SensorResourcesTest {
    private static final Set<Integer> INSTRUMENTS = Set.of(9002, 10003, 10004);

    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    private static Stream<Item> items() {
        return Stream.of(GTSensors.byId().values().stream().map(block -> block.asItem()), GTComputers.switches().stream().map(block -> block.asItem()),
                Stream.of(GTSensors.ELECTROMETER, GTSensors.TACHOMETER, GTSensors.SCANNER, GTSensors.DEBUG_SCANNER).map(item -> (Item) item.get())).flatMap(item -> item);
    }

    @Test
    void everythingIsThere(MinecraftServer server) {
        assertEquals(21, SensorType.values().length);
        assertEquals(20 + 1, GTSensors.byId().size());
        GTSensors.byId().forEach((number, block) -> {
            assertEquals(Set.of(block.asItem()), OldItems.find(OldItems.MACHINES, number));
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
        });
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack pickaxe = GTTools.PICKAXE.get().create(ToolMaterials.of("Steel", "Wood"));
        GTComputers.switches().forEach(port -> assertTrue(wrench.isCorrectToolForDrops(port.get().defaultBlockState())));
        assertTrue(wrench.isCorrectToolForDrops(GTSensors.BUTTON.get().defaultBlockState()));
        GTSensors.sensors().values().forEach(sensor -> assertTrue(pickaxe.isCorrectToolForDrops(sensor.get().defaultBlockState())));
    }

    @Test
    void everySymbolHasAPicture() {
        for (SensorType type : SensorType.values()) {
            if (!type.symbol().isEmpty()) assertNotNull(getClass().getResource("/assets/gregtech/textures/block/machine/sensor/character/" + type.symbol() + ".png"), type.symbol());
        }
    }

    @Test
    void everyTextIsTranslated(MinecraftServer server) throws IOException {
        Map<ResourceLocation, String> files = new HashMap<>();
        SensorAssets.addTo(files);
        ComputerResources.addAssetsTo(files);
        Set<String> known = new HashSet<>(JsonParser.parseString(files.get(ResourceLocation.parse("gregtech:lang/en_us.json"))).getAsJsonObject().keySet());
        for (String folder : List.of("gregtech", "gregtech_reactors", "gregtech_sensors")) {
            try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/assets/" + folder + "/lang/en_us.json"), StandardCharsets.UTF_8)) {
                JsonParser.parseReader(reader).getAsJsonObject().keySet().forEach(key -> assertTrue(known.add(key), "Twice: " + key));
            }
        }
        List<Component> lines = new ArrayList<>();
        items().forEach(item -> {
            ItemStack stack = new ItemStack(item);
            lines.add(item.getName(stack));
            item.appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        });
        Set<String> missing = new TreeSet<>();
        lines.forEach(line -> {
            if (line.getContents() instanceof TranslatableContents text && !known.contains(text.getKey())) missing.add(text.getKey());
        });
        assertEquals(Set.of(), missing);
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        int count = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", SensorResourcesTest::isOurs)) {
            boolean isShaped = recipe.has("width");
            Item expected = itemsFor(recipe.getAsJsonObject("output")).findFirst().orElseThrow().getItem();
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = new ArrayList<>();
                for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                    List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
                    assertTrue(!choices.isEmpty(), "An ingredient is missing: " + recipe);
                    grid.add(first ? choices.getFirst() : choices.getLast());
                }
                ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.size(), isShaped ? recipe.get("height").getAsInt() : 1, grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            count++;
        }
        // Sensors and the button twice each, because alone in the grid they forget their settings.
        assertEquals(2 * (20 + 1) + 2 + 3, count);
        Map<ResourceLocation, String> files = new HashMap<>();
        SensorCrafting.addTo(files);
        assertEquals(count, files.size());
    }

    private static boolean isOurs(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        int number = output.get("meta").getAsInt();
        return switch (output.get("item").getAsString()) {
            case OldItems.MACHINES -> number == 19000 || number == 19001 || GTSensors.byId().containsKey(number);
            case OldItems.SMALL_THINGS -> INSTRUMENTS.contains(number);
            default -> false;
        };
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        return switch (name) {
            case "craftingToolScrewdriver" -> List.of(GTTools.SCREWDRIVER.get().create(ToolMaterials.of("Steel", "Wood")));
            case "craftingToolWrench" -> List.of(GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel")));
            default -> groups.getOrDefault(name, List.of());
        };
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }
}
