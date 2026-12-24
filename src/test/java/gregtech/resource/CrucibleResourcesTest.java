package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.crucible.MoldItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTCrucibles;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.OriginalTools;
import gregtech.tool.ToolMaterials;
import gregtech.tool.ToolTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CrucibleResourcesTest {
    private static final String MACHINES = "gregtech:gt.multitileentity";
    private static final String CLAY = "gregtech:gt.multiitem.randomtools";
    private static final Map<Integer, Item> CLAY_PARTS = GTCrucibles.clayPartsById();
    /** Every item in the original's OreDictionary that the port has, by name. */
    private final Map<String, List<ItemStack>> oreDictionary = new HashMap<>();

    @Test
    void everyModelAndTextureExists(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        CrucibleAssets.addTo(files);
        Set<String> missing = new TreeSet<>();
        files.forEach((file, text) -> {
            JsonObject json = JsonParser.parseString(text).getAsJsonObject();
            if (json.has("textures")) {
                json.getAsJsonObject("textures").asMap().values().stream().map(JsonElement::getAsString)
                        .filter(texture -> !texture.startsWith("#"))
                        .map(texture -> "textures/" + ResourceLocation.parse(texture).getPath() + ".png")
                        .filter(path -> resource(path) == null).forEach(missing::add);
            }
            if (json.has("variants")) {
                json.getAsJsonObject("variants").asMap().values().stream()
                        .map(variant -> ResourceLocation.parse(variant.getAsJsonObject().get("model").getAsString()))
                        .filter(model -> !files.containsKey(model.withPrefix("models/").withSuffix(".json")))
                        .forEach(model -> missing.add(model.toString()));
            }
        });
        // The client draws these by itself, for whatever metal is inside.
        for (Material material : MaterialCatalog.get().materials()) {
            String folder = AnvilAssets.texturePath(material).replace("block_solid", "");
            for (String name : List.of("molten", "block_solid")) {
                if (resource("textures/" + folder + name + ".png") == null) missing.add(folder + name);
            }
        }
        if (resource("textures/block/machine/crucible/solid.png") == null) missing.add("solid");
        assertEquals(Set.of(), missing);
        assertEquals(39, GTCrucibles.crucibles().size());
        assertEquals(39, GTCrucibles.molds().size());
        assertEquals(39, GTCrucibles.basins().size());
        assertEquals(39, GTCrucibles.faucets().size());
        assertEquals(39, GTCrucibles.crossings().size());
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        JsonObject names = JsonParser.parseReader(
                new InputStreamReader(resource("lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        GTCrucibles.all().forEach(block -> assertEquals(block.get().definition().displayName(),
                names.get(block.get().getDescriptionId()).getAsString()));
        CLAY_PARTS.values().forEach(clay -> assertTrue(names.has(clay.getDescriptionId()), clay.toString()));
        assertEquals(35, CLAY_PARTS.size());
    }

    @Test
    void aGoodEnoughPickaxeMinesThem(MinecraftServer server) {
        GTCrucibles.all().forEach(block -> assertTrue(block.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE)));
        var steel = GTCrucibles.crucibles().stream().filter(block -> block.getId().getPath().endsWith("/steel")).findFirst().orElseThrow();
        assertTrue(steel.get().defaultBlockState().is(BlockTags.NEEDS_IRON_TOOL));
        assertFalse(steel.get().defaultBlockState().is(ToolTypes.WRENCH.mineable()));
    }

    /** Crafts all blocks and clay parts with every recipe that the original has for them. */
    @Test
    void craftingIsTheSameAsInTheOriginal(MinecraftServer server) {
        readOreDictionary();
        int same = 0;
        Set<String> missingItems = new TreeSet<>();
        List<String> different = new ArrayList<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", CrucibleResourcesTest::isCovered)) {
            ItemStack expected = result(recipe.getAsJsonObject("output"));
            List<List<ItemStack>> grid = new ArrayList<>();
            for (JsonElement input : recipe.getAsJsonArray("inputs")) grid.add(input.isJsonNull() ? List.of(ItemStack.EMPTY) : itemsFor(input.getAsJsonObject()));
            if (grid.stream().anyMatch(List::isEmpty)) {
                missingItems.add(expected.getItem() + " from " + recipe.getAsJsonArray("inputs"));
                continue;
            }
            int width = recipe.has("width") ? recipe.get("width").getAsInt() : grid.size();
            int variants = grid.stream().mapToInt(List::size).max().orElseThrow();
            for (int variant = 0; variant < variants; variant++) {
                int choice = variant;
                ItemStack[] items = grid.stream().map(options -> options.get(choice % options.size()).copy()).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, width, items.length / width, items);
                if (ItemStack.matches(expected, result)) same++;
                else different.add(expected + " but got " + result + " from " + List.of(items));
            }
        }
        assertEquals(List.of(), different.stream().limit(20).toList(), different.size() + " are different");
        // Tools and arrows that do not exist yet.
        missingItems.forEach(line -> assertTrue(line.contains("gt.metatool") || line.contains("itemMudBrick"), line));
        assertEquals(8, missingItems.size());
        assertEquals(3_694 + 173, same);
    }

    @Test
    void firingClayGivesTheSameMolds(MinecraftServer server) {
        int fired = 0;
        for (JsonElement entry : ReferenceRecipes.read("smelting.json").getAsJsonArray()) {
            JsonObject input = entry.getAsJsonObject().getAsJsonObject("input");
            Item clay = input.get("item").getAsString().equals(CLAY) ? CLAY_PARTS.get(input.get("meta").getAsInt()) : null;
            if (clay == null) continue;
            JsonObject output = entry.getAsJsonObject().getAsJsonObject("output");
            SingleRecipeInput furnace = new SingleRecipeInput(new ItemStack(clay));
            ItemStack result = server.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, server.overworld())
                    .orElseThrow().value().assemble(furnace, server.registryAccess());
            assertEquals(blockById(output.get("meta").getAsInt()), result.getItem());
            Matcher shape = Pattern.compile("gt\\.mold:(\\d+)").matcher(output.has("nbt") ? output.get("nbt").getAsString() : "");
            assertEquals(shape.find() ? Integer.parseInt(shape.group(1)) : 0, MoldItem.shapeOf(result));
            fired++;
        }
        assertEquals(35, fired);
    }

    private static boolean isCovered(JsonObject recipe) {
        if (!recipe.has("output") || result(recipe.getAsJsonObject("output")).isEmpty()) return false;
        // Clay balls only count if they come from one of our clay parts.
        return !recipe.getAsJsonObject("output").get("item").getAsString().equals("minecraft:clay_ball")
                || CLAY_PARTS.keySet().stream().anyMatch(id -> recipe.getAsJsonArray("inputs").toString().endsWith("\"meta\":" + id + "}]")
                && recipe.getAsJsonArray("inputs").toString().contains(CLAY));
    }

    private static ItemStack result(JsonObject output) {
        int count = output.has("count") ? output.get("count").getAsInt() : 1;
        int meta = output.get("meta").getAsInt();
        Item item = switch (output.get("item").getAsString()) {
            case MACHINES -> blockById(meta);
            case CLAY -> CLAY_PARTS.getOrDefault(meta, Items.AIR);
            case "minecraft:clay_ball" -> Items.CLAY_BALL;
            default -> Items.AIR;
        };
        return new ItemStack(item, count);
    }

    private static Item blockById(int id) {
        return GTCrucibles.all().filter(block -> block.get().definition().id() == id).findFirst().<Item>map(block -> block.asItem()).orElse(Items.AIR);
    }

    private void readOreDictionary() {
        for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", candidate -> true)) {
            List<ItemStack> items = new ArrayList<>();
            for (JsonElement item : entry.getAsJsonArray("items")) items.addAll(itemsFor(item.getAsJsonObject()));
            oreDictionary.put(entry.get("name").getAsString(), items);
        }
    }

    /** The items of the port that an ingredient stands for, or none if there are none yet. */
    private List<ItemStack> itemsFor(JsonObject input) {
        if (input.has("ore")) {
            String name = input.get("ore").getAsString();
            return switch (name) {
                case "craftingToolHardHammer" -> tool(GTTools.HARD_HAMMER.get());
                case "craftingToolSoftHammer" -> tool(GTTools.SOFT_HAMMER.get());
                case "craftingToolChisel" -> tool(GTTools.CHISEL.get());
                case "craftingToolWrench" -> tool(GTTools.WRENCH.get());
                case "craftingToolKnife" -> tool(GTTools.KNIFE.get());
                case "craftingToolRollingPin" -> tool(GTTools.ROLLING_PIN.get());
                default -> oreDictionary.getOrDefault(name, List.of());
            };
        }
        if (input.has("prefix")) {
            if (!input.get("item").getAsString().contains("gt.meta") && !input.get("item").getAsString().startsWith("minecraft:")) return List.of();
            ItemStack stack = MaterialItemLookup.stack(input.get("prefix").getAsString(),
                    MaterialCatalog.get().material(input.get("material").getAsString()), 1);
            return stack.isEmpty() ? List.of() : List.of(stack);
        }
        String id = input.get("item").getAsString();
        int meta = input.get("meta").getAsInt();
        if (id.equals(CLAY)) return CLAY_PARTS.containsKey(meta) ? List.of(new ItemStack(CLAY_PARTS.get(meta))) : List.of();
        if (id.equals("gregtech:gt.metatool.01")) {
            input.addProperty("nbt", "{GT.ToolStats:{a:8630s,c:8221s}}");
            return OriginalTools.read(input).stream().toList();
        }
        if (id.startsWith("gregtech:gt.meta.")) return ofForm(id.substring("gregtech:gt.meta.".length()));
        if (id.startsWith("gregtech:gt.stone.")) return rock(id, meta);
        if (id.equals("minecraft:planks")) return List.of(new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.DARK_OAK_PLANKS));
        if (id.equals("minecraft:stained_glass_pane")) return List.of(new ItemStack(Items.RED_STAINED_GLASS_PANE));
        if (id.equals("minecraft:nether_brick")) return List.of(new ItemStack(Items.NETHER_BRICKS));
        if (id.startsWith("minecraft:")) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            return item == Items.AIR ? List.of() : List.of(new ItemStack(item));
        }
        return List.of();
    }

    private static List<ItemStack> rock(String id, int meta) {
        return GTRocks.findOriginal(id, meta).map(block -> List.of(new ItemStack(block.asItem()))).orElse(List.of());
    }

    /** Recipes that take any material. A few stand for all. */
    private static List<ItemStack> ofForm(String form) {
        return MaterialCatalog.get().forms().stream().filter(candidate -> candidate.name().equals(form)).findFirst()
                .map(found -> List.of("Bronze", "Steel", "Oak", "Diamond", "Flint").stream()
                        .map(material -> MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1))
                        .filter(stack -> !stack.isEmpty()).toList())
                .orElse(List.of());
    }

    private static List<ItemStack> tool(MaterialToolItem tool) {
        return List.of(tool.create(ToolMaterials.of("Steel", "Wood")));
    }

    private static InputStream resource(String path) {
        return CrucibleResourcesTest.class.getResourceAsStream("/assets/" + GregTech.MOD_ID + "/" + path);
    }
}
