package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBottles;
import gregtech.registry.GTBurners;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Looks, names, drops and recipes of everything that burns fluids, and of automatic tools. */
@ExtendWith(EphemeralTestServerProvider.class)
class BurnerResourcesTest {
    private static final int BLOCKS = 22 + 22 + 26 + 8 + 8 + 4 + 6;
    private static final String TOOL = "craftingTool";
    private static final Map<String, MaterialToolItem> TOOLS =
            Map.of("Wrench", GTTools.WRENCH.get(), "HardHammer", GTTools.HARD_HAMMER.get());

    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    @Test
    void everyStateHasAModelAndEveryTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BurnerAssets.addTo(files);
        assertEquals(BLOCKS, GTBurners.all().count());
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString).filter(texture -> !texture.startsWith("#"))
                        .forEach(texture -> assertNotNull(getClass().getResource("/assets/gregtech/textures/"
                                + ResourceLocation.parse(texture).getPath() + ".png"), file + " needs " + texture));
            }
        });
        GTBurners.all().forEach(block -> {
            JsonObject variants = json(files, block.getId().withPrefix("blockstates/")).getAsJsonObject("variants");
            assertEquals(block.get().getStateDefinition().getPossibleStates().size(), variants.size(), block.getId().toString());
            block.get().getStateDefinition().getPossibleStates().forEach(state -> {
                // Minecraft wants the properties in any order, but all of them have to be right.
                String values = state.getValues().entrySet().stream().map(entry -> entry.getKey().getName() + "=" + entry.getValue()).sorted().collect(Collectors.joining(","));
                JsonElement variant = variants.asMap().entrySet().stream()
                        .filter(entry -> Stream.of(entry.getKey().split(",")).sorted().collect(Collectors.joining(",")).equals(values))
                        .findFirst().orElseThrow(() -> new AssertionError(block.getId() + " has nothing for " + values)).getValue();
                ResourceLocation model = ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString());
                assertTrue(files.containsKey(model.withPrefix("models/").withSuffix(".json")), model.toString());
            });
        });
    }

    @Test
    void everythingHasTheNameOfTheOriginalAndAllTooltips(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BurnerAssets.addTo(files);
        JsonObject names = json(files, GregTech.id("lang/en_us"));
        JsonObject shipped = JsonParser.parseReader(new InputStreamReader(
                getClass().getResourceAsStream("/assets/gregtech/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        GTBurners.all().forEach(block -> {
            assertEquals(block.get().definition().displayName(), names.get(block.get().getDescriptionId()).getAsString());
            List<Component> lines = new ArrayList<>();
            block.get().appendHoverText(block.toStack(), Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
            assertTrue(lines.size() >= 4);
            lines.forEach(line -> assertHasText(line, names, shipped));
        });
    }

    private static void assertHasText(Component line, JsonObject names, JsonObject shipped) {
        TranslatableContents contents = (TranslatableContents) line.getContents();
        assertTrue(names.has(contents.getKey()) || shipped.has(contents.getKey()), contents.getKey());
        for (Object value : contents.getArgs()) if (value instanceof Component part) assertHasText(part, names, shipped);
    }

    @Test
    void aWrenchPicksThemUp(MinecraftServer server) {
        GTBurners.all().forEach(block -> {
            assertNotSame(LootTable.EMPTY, server.reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, block.getId().withPrefix("blocks/"))));
            assertEquals(16, block.toStack().getMaxStackSize());
            var state = block.get().defaultBlockState();
            assertTrue(state.requiresCorrectToolForDrops());
            int level = block.get().definition().harvestLevel();
            assertTrue(GTTools.WRENCH.get().create(ToolMaterials.of("Adamantium", "Steel")).isCorrectToolForDrops(state), block.getId().toString());
            assertEquals(level <= MaterialCatalog.get().material("Bronze").toolQuality(), GTTools.WRENCH.get().create(ToolMaterials.of("Bronze", "Steel")).isCorrectToolForDrops(state), block.getId() + " " + level);
            assertEquals(Set.of(block.asItem()), OldItems.find("gregtech:gt.multitileentity", block.get().definition().id()));
        });
        for (String tab : new String[] {"heat_exchangers", "automatic_tools"}) {
            assertFalse(BuiltInRegistries.CREATIVE_MODE_TAB.get(GregTech.id(tab)).getIconItem().isEmpty());
        }
    }

    @Test
    void craftingMatchesTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(),
                ReferenceRecipes.stream(entry.getAsJsonArray("items")).flatMap(item -> itemsFor(item.getAsJsonObject())).toList()));
        Set<Item> own = GTBurners.all().map(block -> block.asItem()).collect(Collectors.toSet());
        Set<Item> crafted = new HashSet<>();
        Set<String> waiting = new HashSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> makesOneOf(recipe, own))) {
            Item expected = itemsFor(recipe.getAsJsonObject("output")).findFirst().orElseThrow().getItem();
            assertTrue(crafted.add(expected), "Two recipes for " + expected);
            for (boolean first : new boolean[] {true, false}) {
                List<ItemStack> grid = new ArrayList<>();
                for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                    List<ItemStack> choices = choices(input.getAsJsonObject());
                    if (choices.isEmpty()) waiting.add(expected + " needs " + input);
                    else grid.add(first ? choices.getFirst() : choices.getLast());
                }
                int width = recipe.get("width").getAsInt();
                int height = recipe.get("height").getAsInt();
                if (grid.size() < width * height) continue;
                ItemStack result = Crafting.craft(server, width, height, grid.toArray(ItemStack[]::new));
                assertTrue(result.is(expected) && result.getCount() == 1, expected + " was " + result + " from " + grid);
            }
        }
        GregTech.LOGGER.info("Burners that wait for something: {}", waiting);
        assertEquals(own, crafted);
        assertEquals(Set.of(), waiting);
        Map<ResourceLocation, String> files = new HashMap<>();
        BurnerCrafting.addTo(files);
        assertEquals(crafted.size(), files.size());
    }

    private static boolean makesOneOf(JsonObject recipe, Set<Item> items) {
        return recipe.has("output") && recipe.has("width") && recipe.getAsJsonObject("output").get("item").getAsString().startsWith("gregtech:")
                && itemsFor(recipe.getAsJsonObject("output")).anyMatch(stack -> items.contains(stack.getItem()));
    }

    private List<ItemStack> choices(JsonObject input) {
        if (!input.has("ore")) {
            return input.get("item").getAsString().equals("minecraft:brick_block") ? List.of(new ItemStack(Items.BRICKS)) : itemsFor(input).toList();
        }
        String name = input.get("ore").getAsString();
        if (name.startsWith(TOOL)) return List.of(TOOLS.get(name.substring(TOOL.length())).create(ToolMaterials.of("Steel", "Wood")));
        if (name.equals("itemLubricant")) return List.of(GTBottles.lubricant().toStack());
        return groups.getOrDefault(name, List.of());
    }

    private static Stream<ItemStack> itemsFor(JsonObject old) {
        Set<Item> items = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!items.isEmpty() || !old.has("prefix")) return items.stream().map(ItemStack::new);
        return Stream.of(MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1))
                .filter(stack -> !stack.isEmpty());
    }

    private static JsonObject json(Map<ResourceLocation, String> files, ResourceLocation path) {
        return JsonParser.parseString(files.get(path.withSuffix(".json"))).getAsJsonObject();
    }
}
