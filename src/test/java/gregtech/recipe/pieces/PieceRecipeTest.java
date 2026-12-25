package gregtech.recipe.pieces;

import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.TestLevels;
import gregtech.material.MaterialCatalog;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Joins and splits everything in a crafting grid and compares it with the export. */
@ExtendWith(EphemeralTestServerProvider.class)
class PieceRecipeTest {
    private static final int GRID = 9;

    private record Conversion(Item input, int inputCount, Item output, int outputCount, int slotsBefore) {
        static Conversion of(PieceRules.Example example) {
            return new Conversion(example.input().getItem(), example.input().getCount(),
                    example.output().getItem(), example.output().getCount(), example.slotsBefore());
        }
    }

    @Test
    void theRulesAreThoseOfTheOriginal(MinecraftServer server) {
        Set<Conversion> expected = new HashSet<>();
        Map<String, Integer> missing = new TreeMap<>();
        List<String> rules = new ArrayList<>();
        // Ores are blocks of their own for every ground, and the original has the same number for whole ores and rubble.
        Map<Content, List<Item>> items = BuiltInRegistries.ITEM.stream().filter(item -> MaterialItemLookup.contentOf(new ItemStack(item)).isPresent())
                .collect(Collectors.groupingBy(item -> MaterialItemLookup.contentOf(new ItemStack(item)).orElseThrow()));
        for (JsonObject rule : exportedRules()) {
            String input = rule.get("inputPrefix").getAsString();
            String output = rule.get("outputPrefix").getAsString();
            int inputCount = rule.get("inputCount").getAsInt();
            int outputCount = rule.get("outputCount").getAsInt();
            int slotsBefore = rule.has("emptySlotsBefore") ? rule.get("emptySlotsBefore").getAsInt() : 0;
            rules.add(inputCount + " " + input + " -> " + outputCount + " " + output + " after " + slotsBefore);
            ReferenceRecipes.stream(rule.getAsJsonArray("materials")).forEach(name -> {
                var material = MaterialCatalog.get().material(name.getAsString());
                List<Item> from = items.getOrDefault(new Content(MaterialCatalog.get().form(input), material), List.of());
                ItemStack to = MaterialItemLookup.stack(output, material, outputCount);
                if (from.isEmpty() || to.isEmpty()) missing.merge(groupOf(from.isEmpty() ? input : output), 1, Integer::sum);
                else from.forEach(item -> expected.add(new Conversion(item, inputCount, to.getItem(), outputCount, slotsBefore)));
            });
        }
        assertEquals(183, rules.size());
        assertSame(rules, PieceRules.all().stream().map(rule -> rule.inputCount() + " " + rule.input().name()
                + " -> " + rule.outputCount() + " " + rule.output().name() + " after " + rule.slotsBefore()).toList());

        Set<Conversion> actual = new HashSet<>();
        PieceRules.examples().forEach(example -> actual.add(Conversion.of(example)));
        assertSame(expected, actual);
        Growth.atLeast(49_925, actual.size(), "ways to join and split");
        Growth.checkMissing(Map.of("ores in other grounds", 26_866, "storage blocks", 7966, "planks, and forms the material does not have", 2095, "wires", 45), missing);
    }

    private static String groupOf(String form) {
        if (form.startsWith("ore") && !form.equals("oreRaw")) return "ores in other grounds";
        if (form.startsWith("block")) return "storage blocks";
        return form.startsWith("wire") ? "wires" : "planks, and forms the material does not have";
    }

    /** With the real recipes of the game, of which any could get in the way. */
    @Test
    void everyPieceWorksInTheGrid(MinecraftServer server) {
        Map<String, String> different = new TreeMap<>();
        PieceRules.examples().forEach(example -> {
            ItemStack[] grid = new ItemStack[GRID];
            Arrays.fill(grid, ItemStack.EMPTY);
            for (int slot = 0; slot < example.input().getCount(); slot++) grid[example.slotsBefore() + slot] = example.input().copyWithCount(1);
            ItemStack result = Crafting.craft(server, 3, 3, grid);
            if (!ItemStack.matches(example.output(), result)) different.put(example.input() + " after " + example.slotsBefore(), result.toString());
        });
        // Recipes of today's Minecraft that the original did not have or had taken out. They only win in this arrangement.
        assertEquals(Map.of("1 minecraft:bone_meal after 0", "1 minecraft:white_dye", "1 minecraft:bone_meal after 1", "1 minecraft:white_dye",
                "9 minecraft:bone_meal after 0", "1 minecraft:bone_block",
                "2 minecraft:iron_ingot after 0", "1 minecraft:heavy_weighted_pressure_plate",
                "2 minecraft:gold_ingot after 0", "1 minecraft:light_weighted_pressure_plate",
                "6 minecraft:iron_ingot after 0", "16 minecraft:iron_bars", "6 gregtech:ingot/copper after 0", "2 minecraft:copper_trapdoor"), different);
    }

    @Test
    void thePlaceInTheGridDecides(MinecraftServer server) {
        ItemStack ingot = new ItemStack(Items.IRON_INGOT);
        ItemStack none = ItemStack.EMPTY;
        for (int slot = 0; slot < GRID; slot++) {
            ItemStack[] grid = new ItemStack[GRID];
            Arrays.fill(grid, none);
            grid[slot] = ingot;
            assertCrafted(slot % 2 == 0 ? stack("nugget", "Iron", 9) : stack("chunkGt", "Iron", 4), Crafting.craft(server, 3, 3, grid));
        }
        // Also in the small grid of the inventory.
        assertCrafted(stack("nugget", "Iron", 9), Crafting.craft(server, 2, 2, none, none, ingot, none));
        assertCrafted(stack("chunkGt", "Iron", 4), Crafting.craft(server, 2, 2, none, none, none, ingot));
    }

    @Test
    void piecesCanLieAnywhereButNotTogetherWithOthers(MinecraftServer server) {
        ItemStack pile = stack("dustSmall", "Diamond", 1);
        ItemStack none = ItemStack.EMPTY;
        assertCrafted(stack("dust", "Diamond", 1), Crafting.craft(server, 2, 2, pile, pile, pile, pile));
        assertCrafted(stack("dust", "Diamond", 1), Crafting.craft(server, 3, 3, pile, none, pile, none, none, none, pile, none, pile));
        assertTrue(Crafting.craft(server, 2, 2, pile, pile, pile, none).isEmpty());
        assertTrue(Crafting.craft(server, 2, 2, pile, pile, pile, stack("dustSmall", "Coal", 1)).isEmpty());
        assertTrue(Crafting.craft(server, 2, 2, pile, pile, pile, new ItemStack(Items.DIRT)).isEmpty());
    }

    @Test
    void ordinaryRecipesComeFirst(MinecraftServer server) {
        ItemStack brick = new ItemStack(Items.BRICK);
        ItemStack none = ItemStack.EMPTY;
        ItemStack[] square = {brick, brick, none, brick, brick, none, none, none, none};
        ItemStack[] line = {brick, brick, brick, brick, none, none, none, none, none};
        assertCrafted(new ItemStack(Items.BRICKS), byTheGame(server, square));
        assertCrafted(stack("billet", "ClayBrick", 6), byTheGame(server, line));
        assertCrafted(new ItemStack(Items.IRON_NUGGET), byTheGame(server, stack("nugget", "Iron", 1), none, none, none, none, none, none, none, none));
    }

    /** One look at a full grid must not depend on how many materials there are. */
    @Test
    void lookingIsFast(MinecraftServer server) {
        ItemStack[] grid = new ItemStack[GRID];
        Arrays.fill(grid, stack("nugget", "Copper", 1));
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        PieceRecipe recipe = (PieceRecipe) server.getRecipeManager().byKey(GregTech.id("pieces")).orElseThrow().value();
        long start = System.nanoTime();
        assertTrue(recipe.matches(input, TestLevels.overworld(server)));
        long first = System.nanoTime() - start;
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 20; round++) {
            start = System.nanoTime();
            for (int i = 0; i < 1000; i++) recipe.matches(input, TestLevels.overworld(server));
            best = Math.min(best, (System.nanoTime() - start) / 1000);
        }
        GregTech.LOGGER.info("{} recipes in the game. The first look takes {} us, any other {} ns",
                server.getRecipeManager().getRecipes().size(), first / 1000, best);
        assertTrue(best < 50_000, best + " ns");
    }

    private static void assertSame(Collection<?> expected, Collection<?> actual) {
        Set<Object> missing = new HashSet<>(expected);
        missing.removeAll(actual);
        Set<Object> unknown = new HashSet<>(actual);
        unknown.removeAll(expected);
        assertTrue(missing.isEmpty() && unknown.isEmpty(), () -> missing.size() + " are missing: " + missing.stream().limit(10).toList()
                + "\n" + unknown.size() + " are not in the original: " + unknown.stream().limit(10).toList());
    }

    private static List<JsonObject> exportedRules() {
        return ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.get("type").getAsString().equals("prefixConversion"));
    }

    /** Without the index of {@link Crafting}, so in the order of the game. */
    private static ItemStack byTheGame(MinecraftServer server, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        return server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, TestLevels.overworld(server))
                .map(recipe -> recipe.value().assemble(input, server.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static void assertCrafted(ItemStack expected, ItemStack actual) {
        assertTrue(ItemStack.matches(expected, actual), () -> expected + " but was " + actual + " " + BuiltInRegistries.ITEM.getKey(actual.getItem()));
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
