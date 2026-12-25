package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.cover.Cover;
import gregtech.cover.CoverPicture;
import gregtech.machine.extender.ExtenderBlock;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTCovers;
import gregtech.registry.GTExtenders;
import gregtech.registry.GTLogistics;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Models, names, drops and recipes of everything for logistics, and of extenders, bridges and filters. */
@ExtendWith(EphemeralTestServerProvider.class)
class LogisticsResourcesTest {
    private static final String TOOL = "craftingTool";
    private static final Map<String, MaterialToolItem> TOOLS = Map.of("Screwdriver", GTTools.SCREWDRIVER.get(), "Wrench", GTTools.WRENCH.get(),
            "HardHammer", GTTools.HARD_HAMMER.get(), "SoftHammer", GTTools.SOFT_HAMMER.get(), "WireCutter", GTTools.WIRE_CUTTER.get());

    /** Without laser wire, redstone wire of lumium, and item pipes of electrum and platinum. */
    private static final Map<String, Integer> WAITING = Stream.of(24901, 1086, 1087, 1088, 1089, 30000, 30002, 30255, 30256, 30258, 30259, 30500, 30502, 30755)
            .collect(Collectors.toMap(String::valueOf, number -> 1));

    private final Map<ResourceLocation, String> files = new HashMap<>();
    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    private static Stream<Block> blocks() {
        return Stream.concat(Stream.of(GTLogistics.WIRE.get(), GTLogistics.DRUM.get()), GTExtenders.all().values().stream().map(block -> block.get()));
    }

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        LogisticsAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.values().stream().map(text -> JsonParser.parseString(text).getAsJsonObject()).forEach(json -> {
            if (json.has("textures")) json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                    .filter(texture -> !texture.startsWith("#") && getClass().getResource("/assets/gregtech/textures/" + ResourceLocation.parse(texture).getPath() + ".png") == null)
                    .forEach(missing::add);
            if (json.has("variants")) json.getAsJsonObject("variants").asMap().values().stream().map(variant -> variant.getAsJsonObject().get("model").getAsString())
                    .filter(model -> !files.containsKey(ResourceLocation.parse(model).withPrefix("models/").withSuffix(".json"))).forEach(missing::add);
        });
        assertEquals(Set.of(), missing);
        blocks().filter(ExtenderBlock.class::isInstance).forEach(block -> assertEquals(36, JsonParser.parseString(
                files.get(BuiltInRegistries.BLOCK.getKey(block).withPrefix("blockstates/").withSuffix(".json"))).getAsJsonObject().getAsJsonObject("variants").size()));
        GTLogistics.covers().values().forEach(item -> {
            Cover cover = GTCovers.find(item.toStack());
            assertNotNull(cover, item::toString);
            for (int design = 0; design <= 10; design++) for (Cover.Face face : Cover.Face.values()) for (CoverPicture picture : cover.plate(design, face)) {
                assertNotNull(getClass().getResource("/assets/gregtech/textures/" + picture.texture().getPath() + ".png"), picture.toString());
            }
        });
    }

    @Test
    void theyHaveNamesDropsAndTheRightTools(MinecraftServer server) {
        LogisticsAssets.addTo(files);
        blocks().forEach(block -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, BuiltInRegistries.BLOCK.getKey(block).withPrefix("blocks/"))));
            assertTrue(files.get(ResourceLocation.parse("gregtech:lang/en_us.json")).contains(block.getDescriptionId()));
        });
        ItemStack wrench = GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel"));
        ItemStack cutter = GTTools.WIRE_CUTTER.get().create(ToolMaterials.of("Titanium", "Steel"));
        GTExtenders.all().values().forEach(block -> assertTrue(wrench.isCorrectToolForDrops(block.get().defaultBlockState())));
        assertTrue(cutter.isCorrectToolForDrops(GTLogistics.WIRE.get().defaultBlockState()));
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        Map<String, Integer> missing = new TreeMap<>();
        int same = 0;
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", LogisticsResourcesTest::isOurs)) {
            JsonObject output = recipe.getAsJsonObject("output");
            Item expected = OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).iterator().next();
            boolean isShaped = recipe.has("width");
            int width = isShaped ? recipe.get("width").getAsInt() : recipe.getAsJsonArray("inputs").size();
            int height = isShaped ? recipe.get("height").getAsInt() : 1;
            List<ItemStack> first = grid(recipe, true);
            if (first == null) {
                missing.merge(output.get("meta").getAsString(), 1, Integer::sum);
                continue;
            }
            for (List<ItemStack> grid : List.of(first, grid(recipe, false))) {
                ItemStack result = Crafting.craft(server, width, height, grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
            same++;
        }
        LogisticsCrafting.addTo(files);
        assertEquals(same, files.size(), () -> "One of ours is not in the original. These wait: " + missing);
        Growth.check(WAITING, missing, 32, same);
    }

    private static boolean isOurs(JsonObject recipe) {
        if (!recipe.has("output")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        int number = output.get("meta").getAsInt();
        return switch (output.get("item").getAsString()) {
            case OldItems.TECHNOLOGICAL -> number >= 1086 && number <= 1099;
            case OldItems.MACHINES -> number == 24901 || number == 32072 || number >= 30000 && number <= 30755;
            default -> false;
        };
    }

    /** The first or the last thing that fits into each slot, or null if there is nothing for one. */
    private List<ItemStack> grid(JsonObject recipe, boolean first) {
        List<ItemStack> grid = new ArrayList<>();
        for (JsonElement input : recipe.getAsJsonArray("inputs")) {
            List<ItemStack> choices = input.isJsonNull() ? List.of(ItemStack.EMPTY) : choices(input.getAsJsonObject());
            if (choices.isEmpty()) return null;
            grid.add(first ? choices.getFirst() : choices.getLast());
        }
        return grid;
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) return itemsFor(input).toList();
        String name = input.get("ore").getAsString();
        if (!name.startsWith(TOOL)) return groups.getOrDefault(name, List.of());
        MaterialToolItem tool = TOOLS.get(name.substring(TOOL.length()));
        return List.of(tool.create(ToolMaterials.of(tool == GTTools.SOFT_HAMMER.get() ? "Rubber" : "Steel", "Wood")));
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }
}
