package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.machine.reactor.Coolant;
import gregtech.machine.reactor.RodState;
import gregtech.machine.reactor.RodTooltips;
import gregtech.machine.reactor.RodType.Kind;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ArmorItem;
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
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Names, texts, drops and recipes of reactors, their rods, geiger counters and the radiation suit. {@link AllModelsTest} loads the models. */
@ExtendWith(EphemeralTestServerProvider.class)
class ReactorResourcesTest {
    private static final String TOOL = "craftingTool";
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Screwdriver", GTTools.SCREWDRIVER.get(),
            "MagnifyingGlass", GTTools.MAGNIFYING_GLASS.get(), "WireCutter", GTTools.WIRE_CUTTER.get());
    private static final Map<String, ArmorItem.Type> SUIT = Map.of("head", ArmorItem.Type.HELMET, "chest", ArmorItem.Type.CHESTPLATE,
            "legs", ArmorItem.Type.LEGGINGS, "boots", ArmorItem.Type.BOOTS);
    private static final String SUIT_NAME = "gregtech:gt.armor.hazmat.radiation.";

    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    @Test
    void everythingIsThere(MinecraftServer server) {
        // One empty rod, three without fuel, 17 fuels, each of them depleted, 4 breeders and 4 products.
        assertEquals(1 + 3 + 17 + 17 + 4 + 4, GTReactors.rods().size());
        GTReactors.byId().forEach((number, block) -> {
            assertEquals(Set.of(block.asItem()), OldItems.find(OldItems.MACHINES, number));
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
        });
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Titanium", "Steel"));
        GTReactors.cores().forEach(core -> assertTrue(wrench.isCorrectToolForDrops(core.get().defaultBlockState())));
        GTReactors.rods().values().forEach(rod -> assertEquals(rod.get().definition().harvestLevel() <= 3, wrench.isCorrectToolForDrops(rod.get().defaultBlockState()), rod.toString()));
        for (Coolant coolant : Coolant.values()) {
            GTFluids.get(coolant.fluid());
            GTFluids.get(coolant.hotFluid());
        }
    }

    @Test
    void everyTextIsTranslated(MinecraftServer server) throws IOException {
        Map<ResourceLocation, String> files = new HashMap<>();
        ReactorAssets.addTo(files);
        Set<String> known = new HashSet<>(JsonParser.parseString(files.get(ResourceLocation.parse("gregtech:lang/en_us.json"))).getAsJsonObject().keySet());
        try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/assets/gregtech_reactors/lang/en_us.json"), StandardCharsets.UTF_8)) {
            known.addAll(JsonParser.parseReader(reader).getAsJsonObject().keySet());
        }
        List<Component> lines = new ArrayList<>();
        Stream.of(GTReactors.byId().values().stream().map(block -> block.asItem()), GTReactors.countersById().values().stream().map(item -> (Item) item.get()),
                GTReactors.radiationSuit().values().stream().map(item -> (Item) item.get())).flatMap(items -> items).forEach(item -> {
            ItemStack stack = new ItemStack(item);
            lines.add(item.getName(stack));
            item.appendHoverText(stack, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        });
        GTReactors.rods().values().stream().map(rod -> rod.get().type()).filter(type -> type.kind() == Kind.FUEL).forEach(type -> {
            for (int coolant = 0; coolant < 10; coolant++) RodTooltips.add(type, new RodState(1, 1, 1), 5_000L * coolant, lines);
        });
        Set<String> missing = new TreeSet<>();
        lines.forEach(line -> collectMissing(line, known, missing));
        assertEquals(Set.of(), missing);
    }

    private static void collectMissing(Component line, Set<String> known, Set<String> missing) {
        if (!(line.getContents() instanceof TranslatableContents text)) return;
        if (!known.contains(text.getKey())) missing.add(text.getKey());
        for (Object value : text.getArgs()) if (value instanceof Component part) collectMissing(part, known, missing);
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        int count = 0;
        Map<String, Integer> missing = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", ReactorResourcesTest::isOurs)) {
            if (recipe.getAsJsonArray("inputs").asList().stream().anyMatch(input -> !input.isJsonNull() && choices(input.getAsJsonObject()).isEmpty())) {
                missing.merge("capsule cells", 1, Integer::sum);
                continue;
            }
            boolean isShaped = recipe.has("width");
            Item expected = itemsFor(recipe.getAsJsonObject("output")).findFirst().orElseThrow().getItem();
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = new ArrayList<>();
                for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                    List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
                    grid.add(first ? choices.getFirst() : choices.getLast());
                }
                ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.size(), isShaped ? recipe.get("height").getAsInt() : 1, grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            count++;
        }
        Map<ResourceLocation, String> files = new HashMap<>();
        ReactorCrafting.addTo(files);
        Growth.check(Map.of("capsule cells", 1), missing, 3 + 4, count);
        assertEquals(count, files.size());
    }

    private static boolean isOurs(JsonObject recipe) {
        return recipe.has("output") && itemsFor(recipe.getAsJsonObject("output")).anyMatch(stack ->
                BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().matches("reactor/.*|sensor/geiger_counter|radiation_suit/.*|(empty_)?geiger_counter"));
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        if (name.startsWith(TOOL)) return List.of(TOOLS.get(name.substring(TOOL.length())).create(ToolMaterials.of(name.endsWith("Glass") ? "Glass" : "Steel", "Wood")));
        return groups.getOrDefault(name, List.of());
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        String name = old.get("item").getAsString();
        if (name.startsWith(SUIT_NAME)) return Stream.of(GTReactors.radiationSuit().get(SUIT.get(name.substring(SUIT_NAME.length()))).toStack());
        Set<Item> items = OldItems.find(name, old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }
}
