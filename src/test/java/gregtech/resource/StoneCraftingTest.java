package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.block.RockShape;
import gregtech.recipe.Crafting;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTElectricTools;
import gregtech.registry.GTRocks;
import gregtech.registry.GTTechnology;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** Crafts everything of and with rocks like the original, and compares the groups of stone with its OreDictionary. */
@ExtendWith(EphemeralTestServerProvider.class)
class StoneCraftingTest {
    private static final String ROCKS = "gregtech:gt.stone.";
    private static final Set<String> TOOLS = Set.of("craftingToolHardHammer", "craftingToolChisel", "craftingToolSaw", "craftingToolFile");
    /** Clubs do not exist yet. */
    private static final int CLUB = 24;
    /** What burning boxes, crucibles and the like of stone are made of is tested with them. */
    private static final Set<Integer> TESTED_ELSEWHERE = Set.of(1001, 1002, 1003, 1004, 1701, 1702, 1703, 1704, 1051, 1052, 1053, 1054,
            1751, 1752, 1753, 1754, 1851, 1852, 1853, 1854);

    @Test
    void makesTheSameAsInTheOriginal(MinecraftServer server) {
        List<String> different = new ArrayList<>();
        Map<String, Integer> waiting = new TreeMap<>();
        int same = 0;
        Map<ResourceLocation, String> files = new HashMap<>();
        RockData.addTo(files);
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", StoneCraftingTest::isAboutStone)) {
            JsonObject output = recipe.getAsJsonObject("output");
            boolean isClub = output.get("item").getAsString().equals("gregtech:gt.metatool.01") && output.get("meta").getAsInt() == CLUB;
            boolean isElsewhere = output.get("item").getAsString().equals(OldItems.MACHINES) && TESTED_ELSEWHERE.contains(output.get("meta").getAsInt());
            if (isClub || isElsewhere) {
                waiting.merge(isClub ? "clubs" : "elsewhere", 1, Integer::sum);
                continue;
            }
            JsonArray inputs = recipe.getAsJsonArray("inputs");
            List<List<ItemStack>> choices = new ArrayList<>();
            String missing = null;
            boolean isVanilla = output.get("item").getAsString().startsWith("minecraft:");
            for (JsonElement input : inputs) {
                List<ItemStack> stacks = input.isJsonNull() ? List.of(ItemStack.EMPTY) : stacksFor(input.getAsJsonObject());
                // Recipes of vanilla take no other redstone.
                if (isVanilla && stacks.stream().anyMatch(stack -> stack.is(Items.REDSTONE))) stacks = List.of(new ItemStack(Items.REDSTONE));
                if (stacks.isEmpty()) missing = input.toString();
                choices.add(stacks);
            }
            if (missing != null) {
                waiting.merge(missing, 1, Integer::sum);
                continue;
            }
            Item expected = itemOf(output).orElseThrow(() -> new AssertionError(output));
            // Vanilla has a slab of its own for mossy cobblestone now.
            if (output.get("item").getAsString().equals("minecraft:stone_slab")) {
                choices.replaceAll(stacks -> stacks.stream().filter(stack -> !stack.is(Items.MOSSY_COBBLESTONE)).toList());
            }
            // A rock becomes a gear of its own, because that recipe comes first.
            if (output.has("prefix") && output.get("prefix").getAsString().equals("gearGtSmall") && output.get("material").getAsString().equals("Stone")) {
                choices.set(0, List.of(new ItemStack(Items.STONE)));
            }
            boolean isShaped = recipe.get("type").getAsString().equals("shaped");
            int most = choices.stream().mapToInt(List::size).max().orElseThrow();
            // Every item of a group once, the same in all places.
            for (int choice = 0; choice < most; choice++) {
                int number = choice;
                ItemStack[] grid = choices.stream().map(stacks -> stacks.get(number % stacks.size()).copy()).toArray(ItemStack[]::new);
                ItemStack result = Crafting.craft(server, isShaped ? recipe.get("width").getAsInt() : grid.length,
                        isShaped ? recipe.get("height").getAsInt() : 1, grid);
                if (!result.is(expected) || result.getCount() != output.get("count").getAsInt()) different.add(inputs + " -> " + output.get("item") + " but was " + result + " with " + List.of(grid));
            }
            same++;
        }
        assertEquals("", String.join("\n", different), different.size() + " differ");
        assertEquals(Map.of("clubs", 21, "elsewhere", 20), waiting);
        assertEquals(1020, same);

        // Nothing beyond them, but the moss of other mods: three clean shapes of 17 rocks. The others are 11 recipes of vanilla.
        long own = files.keySet().stream().filter(file -> file.getPath().startsWith("recipe/")).count();
        assertEquals(same - 11 + 3 * 17, own);
    }

    private static boolean isAboutStone(JsonObject recipe) {
        if (!recipe.has("output") || !recipe.has("inputs")) return false;
        JsonObject output = recipe.getAsJsonObject("output");
        String item = output.get("item").getAsString();
        String all = recipe.toString();
        if (item.equals("gregtech:gt.metatool.01") && output.get("meta").getAsInt() != CLUB) return false;
        if (item.equals(OldItems.SMALL_THINGS)) return output.get("meta").getAsInt() >= 6000 && output.get("meta").getAsInt() <= 6002;
        // Slabs of vanilla that do not exist in this way any more are left out.
        return all.contains(ROCKS) || all.matches(".*\"ore\":\"(stone[A-Z]\\w*|stone|cobblestone)\".*") && !all.contains("stoneBedrock")
                || item.equals("minecraft:stone_stairs") && all.contains("rockGt");
    }

    private static List<ItemStack> stacksFor(JsonObject input) {
        if (!input.has("ore")) return OldItems.find(input.get("item").getAsString(), input.get("meta").getAsInt()).stream().map(ItemStack::new).toList();
        String name = input.get("ore").getAsString();
        if (name.equals("craftingToolDrill")) return List.of(new ItemStack(GTElectricTools.get("hand_drill_lv")));
        if (TOOLS.contains(name)) return List.of(tool(switch (name) {
            case "craftingToolChisel" -> GTTools.CHISEL.get();
            case "craftingToolSaw" -> GTTools.SAW.get();
            case "craftingToolFile" -> GTTools.FILE.get();
            default -> GTTools.HARD_HAMMER.get();
        }));
        if (name.startsWith("gt:circuit")) return List.of(GTTechnology.get(30300 + name.charAt(name.length() - 1) - '0').toStack());
        Optional<ItemStack> simple = Optional.ofNullable(switch (name) {
            case "stickAnyIronOrSteel" -> part("stick", "Steel");
            case "stickWood" -> new ItemStack(Items.STICK);
            case "plankAnyWood", "plankWood" -> new ItemStack(Items.OAK_PLANKS);
            case "dustRedstone" -> new ItemStack(Items.REDSTONE);
            case "stickAnyWood" -> new ItemStack(Items.STICK);
            case "craftingQuartz" -> new ItemStack(Items.QUARTZ);
            case "craftingPistonIngot" -> new ItemStack(Items.IRON_INGOT);
            case "buttonStone" -> new ItemStack(Items.STONE_BUTTON);
            case "container1000lava" -> new ItemStack(Items.LAVA_BUCKET);
            case "container1000water" -> new ItemStack(Items.WATER_BUCKET);
            case "craftingRedstoneTorch" -> new ItemStack(Items.REDSTONE_TORCH);
            default -> null;
        });
        if (simple.isPresent()) return List.of(simple.get());
        // Rocks and rods of one material.
        for (MaterialForm form : MaterialCatalog.get().forms()) {
            if (!Set.of("rockGt", "stick", "casingMachine").contains(form.name()) || !name.startsWith(form.name())) continue;
            String material = name.substring(form.name().length());
            Optional<ItemStack> part = MaterialCatalog.get().materials().stream().filter(candidate -> candidate.name().equals(material)).findFirst()
                    .map(found -> MaterialItemLookup.stack(form.name(), found, 1)).filter(stack -> !stack.isEmpty());
            if (part.isPresent()) return List.of(part.get());
        }
        return Groups.ITEMS.getOrDefault(name, Set.of()).stream().map(ItemStack::new).toList();
    }

    /** The original's OreDictionary with today's items. */
    private static final class Groups {
        private static final Map<String, Set<Item>> ITEMS = new HashMap<>();

        static {
            for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", candidate -> candidate.get("name").getAsString()
                    .matches("stone.*|cobblestone|itemRedstone|craftingPiston|craftingFirestarter|soulsand|obsidian"))) {
                Set<Item> items = new HashSet<>();
                entry.getAsJsonArray("items").forEach(item -> itemOf(item.getAsJsonObject()).ifPresent(items::add));
                ITEMS.put(entry.get("name").getAsString(), items);
            }
        }
    }

    private static Optional<Item> itemOf(JsonObject old) {
        String name = old.get("item").getAsString();
        if (old.has("prefix") && !name.startsWith(ROCKS)) {
            MaterialCatalog catalog = MaterialCatalog.get();
            return MaterialItemLookup.find(catalog.form(old.get("prefix").getAsString()), catalog.material(old.get("material").getAsString()));
        }
        // What was the ordinary slab of stone is called like this now.
        if (name.equals("minecraft:stone_slab") && old.get("meta").getAsInt() == 0) return Optional.of(Items.STONE_SLAB);
        return OldItems.find(name, old.get("meta").getAsInt()).stream().findFirst();
    }

    private static ItemStack part(String form, String material) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), 1);
    }

    private static ItemStack tool(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    @Test
    void groupsHaveTheSameMembersAsInTheOriginal(MinecraftServer server) {
        Map<String, ResourceLocation> tags = new HashMap<>();
        for (StoneGroups group : StoneGroups.values()) tags.put(group.originalName(), group.tag());
        GTRocks.rocks().keySet().forEach(rock -> tags.put("stone" + rock.material(), StoneGroups.ofRock(rock.material())));
        int compared = 0;
        for (JsonObject entry : ReferenceRecipes.readMatching("oredict.json.gz", candidate -> tags.containsKey(candidate.get("name").getAsString()))) {
            Set<String> expected = new TreeSet<>();
            entry.getAsJsonArray("items").forEach(element -> {
                JsonObject item = element.getAsJsonObject();
                OldItems.find(item.get("item").getAsString(), item.get("meta").getAsInt()).forEach(today -> expected.add(today.toString()));
            });
            Set<String> actual = new TreeSet<>();
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, tags.get(entry.get("name").getAsString())))
                    .forEach(item -> actual.add(item.value().toString()));
            assertEquals(expected, actual, entry.get("name").getAsString());
            compared++;
        }
        assertEquals(tags.size(), compared);
        assertEquals(14, Arrays.stream(RockShape.values()).filter(RockShape::isPure).count());
    }
}
