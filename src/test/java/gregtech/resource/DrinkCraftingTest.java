package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTExplosives;
import gregtech.registry.GTSmallTanks;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoodenBuckets;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Crafts bottles, wooden buckets, small containers, nozzles and boomsticks with the recipes of the original, with everything that fits into them. */
@ExtendWith(EphemeralTestServerProvider.class)
class DrinkCraftingTest {
    private static final String BOTTLES = "gregtech:gt.multiitem.bottles";
    private static final String SMALL_BENDING_CYLINDER = "craftingToolBendingCylinderSmall";
    /** One item for each group with thousands of them. The others are tried in turn. */
    private static final int MOST_VARIANTS = 60;
    private final Map<String, List<ItemStack>> groups = new HashMap<>();

    private static boolean isOurs(JsonObject output) {
        String item = output.get("item").getAsString();
        int meta = output.get("meta").getAsInt();
        return item.equals(BOTTLES) || item.equals(OldItems.SMALL_THINGS) && (meta >= 2000 && meta < 2900 || GTSmallTanks.clayPartsById().containsKey(meta))
                || item.equals(OldItems.MACHINES) && (GTSmallTanks.byId().containsKey(meta) || GTExplosives.byId().containsKey(meta));
    }

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> true).forEach(entry -> groups.put(entry.get("name").getAsString(), members(entry)));
        int same = 0;
        Map<String, Integer> missing = new TreeMap<>();
        Set<String> mistakes = new TreeSet<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output") && isOurs(recipe.getAsJsonObject("output")))) {
            JsonObject output = recipe.getAsJsonObject("output");
            ItemStack expected = new ItemStack(OldItems.find(output.get("item").getAsString(), output.get("meta").getAsInt()).iterator().next(), output.get("count").getAsInt());
            List<List<ItemStack>> choices = new ArrayList<>();
            Optional<String> absent = Optional.empty();
            for (JsonElement input : recipe.getAsJsonArray("inputs")) {
                List<ItemStack> items = input.isJsonNull() ? List.of(ItemStack.EMPTY) : itemsFor(input.getAsJsonObject());
                if (items.isEmpty()) absent = Optional.of(input.toString());
                choices.add(items);
            }
            if (absent.isPresent()) {
                missing.merge(absent.get(), 1, Integer::sum);
                continue;
            }
            int width = recipe.has("width") ? recipe.get("width").getAsInt() : 3;
            int height = recipe.has("height") ? recipe.get("height").getAsInt() : (choices.size() + 2) / 3;
            while (choices.size() < width * height) choices.add(List.of(ItemStack.EMPTY));
            int variants = Math.min(MOST_VARIANTS, choices.stream().mapToInt(List::size).max().orElse(1));
            for (int variant = 0; variant < variants; variant++) {
                int number = variant;
                ItemStack[] grid = choices.stream().map(items -> items.get(number % items.size()).copy()).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, width, height, grid);
                if (!ItemStack.matches(expected, result)) mistakes.add(expected + " of " + List.of(grid) + " is " + result);
            }
            same++;
        }
        assertEquals("", String.join("\n", mistakes.stream().limit(10).toList()), mistakes.size() + " differ");
        // Nozzles of metal take a small bending cylinder.
        Growth.check(Map.of("{\"ore\":\"" + SMALL_BENDING_CYLINDER + "\"}", 5), missing, 72 - 5, same);
        // Nothing beyond that, but for the clay that becomes balls again.
        Map<ResourceLocation, String> files = GeneratedPacks.createFiles(PackType.SERVER_DATA);
        Set<Item> items = ourItems();
        Set<ResourceLocation> ours = new HashSet<>();
        files.forEach((file, content) -> {
            if (!file.getPath().startsWith("recipe/") || !content.contains("\"minecraft:crafting_") || !content.contains("\"result\":{\"id\":\"")) return;
            String result = content.replaceAll(".*\"result\":\\{\"id\":\"([^\"]*)\".*", "$1");
            if (items.contains(BuiltInRegistries.ITEM.get(ResourceLocation.parse(result)))) ours.add(file);
        });
        assertEquals(72, ours.size(), ours.toString());
    }

    /** Everything that this area makes. */
    private static Set<Item> ourItems() {
        Set<Item> items = new HashSet<>();
        for (int bottle = 0; bottle < Short.MAX_VALUE; bottle++) items.addAll(OldItems.find(BOTTLES, bottle));
        GTWoodenBuckets.byId().values().forEach(bucket -> items.add(bucket.get()));
        GTSmallTanks.clayPartsById().values().forEach(clay -> items.add(clay.get()));
        GTSmallTanks.byId().values().forEach(block -> items.add(block.asItem()));
        GTExplosives.byId().values().forEach(block -> items.add(block.asItem()));
        return items;
    }

    private List<ItemStack> members(JsonObject entry) {
        return ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(JsonElement::getAsJsonObject).flatMap(item -> items(item).stream()).toList();
    }

    private static List<ItemStack> items(JsonObject old) {
        Set<Item> own = OldItems.find(old.get("item").getAsString(), old.get("meta").getAsInt());
        if (!own.isEmpty()) return own.stream().map(ItemStack::new).toList();
        if (!old.has("prefix")) return List.of();
        ItemStack stack = MaterialItemLookup.stack(old.get("prefix").getAsString(), MaterialCatalog.get().material(old.get("material").getAsString()), 1);
        return stack.isEmpty() ? List.of() : List.of(stack);
    }

    private List<ItemStack> itemsFor(JsonObject input) {
        if (!input.has("ore")) return items(input);
        String name = input.get("ore").getAsString();
        if (name.startsWith("craftingTool")) {
            return switch (name) {
                case SMALL_BENDING_CYLINDER -> BuiltInRegistries.ITEM.getTag(GTTools.usableAs("small_bending_cylinder"))
                        .flatMap(tag -> tag.stream().findFirst()).map(tool -> List.of(new ItemStack(tool))).orElse(List.of());
                case "craftingToolKnife" -> tool(GTTools.KNIFE.get());
                case "craftingToolRollingPin" -> tool(GTTools.ROLLING_PIN.get());
                case "craftingToolHardHammer" -> tool(GTTools.HARD_HAMMER.get());
                case "craftingToolWrench" -> tool(GTTools.WRENCH.get());
                case "craftingToolScrewdriver" -> tool(GTTools.SCREWDRIVER.get());
                case "craftingToolSaw" -> tool(GTTools.SAW.get());
                case "craftingToolWireCutter" -> tool(GTTools.WIRE_CUTTER.get());
                default -> throw new AssertionError("Unknown tool: " + name);
            };
        }
        if (name.equals("bottleEmpty")) return List.of(new ItemStack(Items.GLASS_BOTTLE));
        if (name.equals("itemClay")) return List.of(new ItemStack(Items.CLAY_BALL));
        return groups.getOrDefault(name, List.of());
    }

    private static List<ItemStack> tool(MaterialToolItem tool) {
        return List.of(tool.create(ToolMaterials.of("Steel", "Wood")));
    }

    @Test
    void gluesAndDyesAreTagged(MinecraftServer server) {
        TagKey<Item> glue = TagKey.create(Registries.ITEM, WoodData.GLUE);
        for (int bottle : new int[] {2200, 2201, 2202, 32_762, 32_766}) assertTrue(new ItemStack(OldItems.find(BOTTLES, bottle).iterator().next()).is(glue));
        for (int bucket = 2015; bucket < 2900; bucket += 100) assertTrue(new ItemStack(OldItems.find(OldItems.SMALL_THINGS, bucket).iterator().next()).is(glue));
        ReferenceRecipes.readMatching("oredict.json.gz", entry -> entry.get("name").getAsString().matches("dye[A-Z].*")).forEach(entry -> {
            String color = entry.get("name").getAsString().substring(3).replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
            TagKey<Item> dyes = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dyes/" + color));
            ReferenceRecipes.stream(entry.getAsJsonArray("items")).map(JsonElement::getAsJsonObject).filter(item -> item.get("item").getAsString().equals(BOTTLES))
                    .forEach(item -> assertTrue(items(item).getFirst().is(dyes), item + " is " + color));
        });
    }

    @Test
    void furnacesHardenClay(MinecraftServer server) {
        Map<ResourceLocation, String> files = GeneratedPacks.createFiles(PackType.SERVER_DATA);
        assertTrue(files.values().stream().anyMatch(recipe -> recipe.contains("minecraft:smelting") && recipe.contains("gregtech:clay_cup") && recipe.contains("cup/porcelain")));
        assertTrue(files.values().stream().anyMatch(recipe -> recipe.contains("minecraft:smelting") && recipe.contains("gregtech:clay_jug") && recipe.contains("jug/ceramic")));
    }
}
