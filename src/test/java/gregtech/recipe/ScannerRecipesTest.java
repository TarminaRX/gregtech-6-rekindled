package gregtech.recipe;

import com.google.gson.JsonObject;
import gregtech.TestLevels;
import gregtech.bee.BumblebeeItem;
import gregtech.item.Blueprint;
import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import gregtech.recipe.RecipeComparison.Facts;
import gregtech.registry.GTBooks;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Compares scanners, printers and analyzers with the examples in the export. Those have empty books and no data on their
 * sticks, so the test puts something on them.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class ScannerRecipesTest {
    private static final int FIRST_STICK = 32001;
    private static final int EVERY_INK = 1000;
    private static final List<String> INKS = List.of("black", "cyan", "magenta", "yellow", "white", "blue");

    private static ItemStack stick(int version) {
        return GTTechnology.get(FIRST_STICK - 1 + version).toStack();
    }

    private static ItemStack book(ItemLike item, int pages) {
        ItemStack book = new ItemStack(item);
        List<Filterable<Component>> text = new ArrayList<>();
        for (int page = 0; page < pages; page++) text.add(Filterable.passThrough(Component.literal("Page " + page)));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("On Steam"), "Somebody", 1, text, true));
        return book;
    }

    private static ItemStack map(int id) {
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, new MapId(id));
        return map;
    }

    /** For a crafting table. */
    private static UsbData blueprint(ServerLevel level) {
        List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        for (int place : List.of(0, 1, 3, 4)) grid.set(place, new ItemStack(Items.OAK_PLANKS));
        return new UsbData(1, UsbData.BLUEPRINT, new Blueprint(grid, new ItemStack(Items.CRAFTING_TABLE)).write(level.registryAccess()));
    }

    private static UsbData picture(Block block) {
        return new UsbData(1, UsbData.CANVAS, CanvasPicture.write(block.defaultBlockState()));
    }

    private static Optional<MachineRecipe> scan(ServerLevel level, ItemStack... items) {
        return VisualScannerRecipes.VISUAL_SCANNER.find(level, new MachineInputs(List.of(items), List.of()));
    }

    private static UsbData scanned(ServerLevel level, ItemStack item) {
        return UsbData.of(scan(level, item, stick(1)).orElseThrow().outputs().getFirst().item()).orElseThrow();
    }

    private static Optional<MachineRecipe> print(ServerLevel level, ItemStack... items) {
        return PrinterRecipes.PRINTER.find(level, new MachineInputs(List.of(items), INKS.stream().map(color -> ink(color, EVERY_INK)).toList()));
    }

    private static FluidStack ink(String color, int amount) {
        return new FluidStack(GTFluids.get("dye.chemical." + color), amount);
    }

    /** Puts something on an item of the export. */
    private static ItemStack filled(ServerLevel level, ItemStack stack) {
        if (stack.is(GTPaper.BLUEPRINT.asItem())) return blueprint(level).writeTo(stack);
        if (GTPaper.isCanvas(stack)) return picture(Blocks.FURNACE).writeTo(stack);
        if (stack.is(Items.FILLED_MAP)) return map(5);
        boolean isBook = stack.is(Items.WRITTEN_BOOK) || stack.is(GTPaper.PRINTED_PAGES.asItem()) || stack.is(GTPaper.MANY_PRINTED_PAGES.asItem())
                || GTBooks.isBook(stack);
        return isBook ? book(stack.getItem(), stack.is(GTPaper.MANY_PRINTED_PAGES.asItem()) ? 51 : 50) : stack;
    }

    private static Facts factsOf(JsonObject recipe, List<ItemStack> inputs, List<ItemStack> outputs) {
        return Facts.of(new MachineRecipe(inputs.stream().map(input -> input.getCount() == 0 ? RecipeInput.kept(stick(1)) : RecipeInput.used(input)).toList(),
                outputs.stream().map(RecipeOutput::certain).toList(),
                ReferenceRecipes.stream(recipe.getAsJsonArray("fluidInputs")).map(fluid -> fluid.getAsJsonObject())
                        .map(fluid -> new FluidStack(GTFluids.get(fluid.get("fluid").getAsString()), fluid.get("amount").getAsInt())).toList(),
                List.of(), recipe.get("eut").getAsLong(), recipe.get("duration").getAsLong()));
    }

    /** Empty if one is missing, which is then counted. */
    private static List<ItemStack> stacks(JsonObject recipe, String side, Map<String, Integer> missing) {
        List<ItemStack> stacks = new ArrayList<>();
        for (var element : recipe.getAsJsonArray(side)) {
            JsonObject old = element.getAsJsonObject();
            List<Item> items = OriginalItems.itemsFor(old);
            if (items.isEmpty()) {
                missing.merge(RecipeComparison.shortName(old), 1, Integer::sum);
                return List.of();
            }
            int count = old.get("count").getAsInt();
            stacks.add(new ItemStack(items.getFirst(), Math.max(count, 1)));
            if (count == 0) stacks.getLast().setCount(0);
        }
        return stacks;
    }

    private static List<JsonObject> examples(String map) {
        return ReferenceRecipes.stream(ReferenceRecipes.read("recipes/gt.recipe." + map + ".json.gz").getAsJsonObject().getAsJsonArray("recipes"))
                .map(recipe -> recipe.getAsJsonObject()).toList();
    }

    @Test
    void scannersDoWhatTheExamplesSay(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Map<String, Integer> missing = new TreeMap<>();
        int same = 0;
        for (JsonObject recipe : examples("scannervisuals")) {
            List<ItemStack> inputs = stacks(recipe, "inputs", missing);
            if (inputs.isEmpty()) continue;
            ItemStack paper = filled(level, inputs.getFirst());
            Facts expected = factsOf(recipe, inputs, stacks(recipe, "outputs", missing));
            for (List<ItemStack> order : List.of(List.of(paper, stick(1)), List.of(stick(1), paper))) {
                MachineRecipe found = scan(level, order.toArray(ItemStack[]::new)).orElseThrow(() -> new AssertionError(recipe));
                assertEquals(expected, Facts.of(found));
                assertTrue(ItemStack.matches(paper, found.outputs().getLast().item()), "It stays as it is");
                assertTrue(UsbData.of(found.outputs().getFirst().item()).isPresent());
            }
            same++;
        }
        Growth.check(Map.of(), missing, 50, same);
    }

    @Test
    void printersDoWhatTheExamplesSay(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Map<String, Integer> missing = new TreeMap<>();
        int same = 0;
        for (JsonObject recipe : examples("printer")) {
            List<ItemStack> inputs = stacks(recipe, "inputs", missing);
            List<ItemStack> outputs = stacks(recipe, "outputs", missing);
            if (outputs.isEmpty()) continue;
            if (GTBooks.isBook(outputs.getFirst())) {
                // The one that is real: a manual, without a stick.
                MachineRecipe found = print(level, inputs.getFirst()).orElseThrow(() -> new AssertionError(recipe));
                assertEquals(factsOf(recipe, inputs, outputs), Facts.of(found));
                String nbt = recipe.getAsJsonArray("outputs").get(0).getAsJsonObject().get("nbt").getAsString();
                assertEquals(nbt.replaceAll(".*book:\"([^\"]+)\".*", "$1"), found.outputs().getFirst().item().get(GTBooks.BOOK.get()));
                same++;
                continue;
            }
            ItemStack original = filled(level, outputs.getFirst());
            ItemStack stick = scanned(level, original).writeTo(stick(1));
            MachineRecipe found = print(level, inputs.getFirst(), stick).orElseThrow(() -> new AssertionError(recipe));
            assertEquals(factsOf(recipe, inputs, outputs), Facts.of(found));
            ItemStack print = found.outputs().getFirst().item();
            print.remove(DataComponents.CUSTOM_NAME);
            assertTrue(ItemStack.matches(original, print), "The print is a copy");
            assertTrue(ItemStack.matches(stick, found.inputs().getLast().item()), "The stick stays");
            same++;
        }
        Growth.check(Map.of(), missing, 22, same);
    }

    @Test
    void sticksOfAllVersionsWorkAndForgetWhatWasOnThem(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (int version = 1; version <= 4; version++) {
            ItemStack old = picture(Blocks.STONE).writeTo(stick(version));
            ItemStack written = scan(level, map(3), old).orElseThrow().outputs().getFirst().item();
            assertEquals(new UsbData(1, UsbData.MAP, scanned(level, map(3)).content()), UsbData.of(written).orElseThrow());
            assertTrue(print(level, new ItemStack(Items.MAP), written).isPresent());
        }
        assertTrue(scan(level, map(3), GTTechnology.get(32011).toStack()).isEmpty(), "A cable is no stick");
        assertTrue(scan(level, stick(1), stick(1)).isEmpty());
        assertTrue(scan(level, map(3)).isEmpty());
    }

    @Test
    void nothingToSeeOnEmptyPaper(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        for (GTPaper.Entry paper : GTPaper.byId().values()) assertTrue(scan(level, new ItemStack(paper), stick(1)).isEmpty(), paper.name());
        for (Item item : List.of(Items.WRITTEN_BOOK, Items.WRITABLE_BOOK, Items.FILLED_MAP, Items.MAP, Items.PAPER, Items.STICK, Items.REDSTONE, Items.OAK_SIGN,
                Items.CAKE, Items.SKELETON_SKULL)) {
            assertTrue(scan(level, new ItemStack(item), stick(1)).isEmpty(), item.toString());
        }
        assertTrue(print(level, new ItemStack(Items.PAPER, 64), stick(1)).isEmpty());
    }

    @Test
    void blocksAreScannedFromWhateverStandsForThem(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Map<Item, Block> blocks = Map.ofEntries(Map.entry(Items.STONE, Blocks.STONE), Map.entry(Items.STRING, Blocks.COBWEB), Map.entry(Items.WHEAT, Blocks.WHEAT),
                Map.entry(Items.WHEAT_SEEDS, Blocks.WHEAT), Map.entry(Items.CARROT, Blocks.CARROTS), Map.entry(Items.POISONOUS_POTATO, Blocks.POTATOES),
                Map.entry(Items.MELON_SLICE, Blocks.MELON_STEM), Map.entry(Items.PUMPKIN_SEEDS, Blocks.PUMPKIN_STEM), Map.entry(Items.COCOA_BEANS, Blocks.COCOA),
                Map.entry(Items.SUGAR_CANE, Blocks.SUGAR_CANE), Map.entry(Items.NETHER_WART, Blocks.NETHER_WART), Map.entry(Items.SNOWBALL, Blocks.SNOW_BLOCK),
                Map.entry(Items.LAVA_BUCKET, Blocks.LAVA), Map.entry(Items.ENDER_PEARL, Blocks.NETHER_PORTAL), Map.entry(Items.FLOWER_POT, Blocks.FLOWER_POT),
                Map.entry(Items.IRON_DOOR, Blocks.IRON_DOOR), Map.entry(Items.FLINT_AND_STEEL, Blocks.FIRE), Map.entry(Items.REPEATER, Blocks.REPEATER));
        blocks.forEach((item, block) -> {
            UsbData data = scanned(level, new ItemStack(item));
            assertEquals(UsbData.CANVAS, data.kind());
            assertEquals(block, CanvasPicture.read(data.content()).orElseThrow().getBlock());
        });
    }

    @Test
    void eachPaperOnlyTakesWhatFitsOnIt(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ItemStack picture = picture(Blocks.STONE).writeTo(stick(1));
        ItemStack canvas = new ItemStack(GTPaper.canvas(DyeColor.WHITE));
        ItemStack painted = print(level, canvas, picture).orElseThrow().outputs().getFirst().item();
        assertTrue(print(level, painted, picture).isEmpty(), "There is a picture on it already");
        assertTrue(print(level, new ItemStack(Items.PAPER, 64), picture).isEmpty());
        assertTrue(print(level, canvas, blueprint(level).writeTo(stick(1))).isEmpty());
        assertTrue(print(level, new ItemStack(Items.PAPER, 64), scanned(level, map(1)).writeTo(stick(1))).isEmpty());

        ItemStack text = scanned(level, book(Items.WRITTEN_BOOK, 50)).writeTo(stick(1));
        assertTrue(print(level, new ItemStack(Items.PAPER, 2), text).isEmpty(), "Too little paper");
        assertTrue(print(level, new ItemStack(Items.PAPER, 3), text).isPresent());
        assertTrue(PrinterRecipes.PRINTER.find(level, new MachineInputs(List.of(new ItemStack(Items.PAPER, 3), text), List.of(ink("black", 71)))).isEmpty(), "Too little ink");
    }

    @Test
    void blueprintsAreNamedAfterWhatTheyMake(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        ItemStack print = print(level, new ItemStack(Items.PAPER), blueprint(level).writeTo(stick(1))).orElseThrow().outputs().getFirst().item();
        assertEquals("Crafting Table", print.getHoverName().getString());
        Blueprint read = Blueprint.read(level.registryAccess(), UsbData.of(print, UsbData.BLUEPRINT).orElseThrow()).orElseThrow();
        assertTrue(read.grid().get(4).is(Items.OAK_PLANKS));
        assertTrue(read.grid().get(8).isEmpty());
        assertTrue(read.result().is(Items.CRAFTING_TABLE));
    }

    @Test
    void automationBringsEverythingButOnlyTheRightInk(MinecraftServer server) {
        assertTrue(VisualScannerRecipes.VISUAL_SCANNER.accepts(null, new ItemStack(Items.STICK)));
        assertTrue(PrinterRecipes.PRINTER.accepts(null, new ItemStack(Items.STICK)));
        for (String color : INKS) assertTrue(PrinterRecipes.PRINTER.accepts(null, ink(color, 1)), color);
        assertFalse(PrinterRecipes.PRINTER.accepts(null, ink("red", 1)));
        assertFalse(PrinterRecipes.PRINTER.accepts(null, new FluidStack(GTFluids.get("squidink"), 1)));
    }

    /** The original only knows plants of other mods. BeeRecipesTest has the bees. */
    @Test
    void analyzersOnlyKnowPlantsOfOtherModsAndBees(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        assertEquals(List.of(), examples("plantalyzer"));
        FluidStack honey = new FluidStack(GTFluids.get("for.honey"), 1000);
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR && !(item instanceof BumblebeeItem)).map(item -> new ItemStack(item, 64)).forEach(stack -> {
            assertTrue(PlantalyzerRecipes.PLANTALYZER.find(level, new MachineInputs(List.of(stack), List.of())).isEmpty(), stack.toString());
            assertTrue(BumblelyzerRecipes.BUMBLELYZER.find(level, new MachineInputs(List.of(stack), List.of(honey))).isEmpty(), stack.toString());
        });
        Map<String, Integer> missing = new TreeMap<>();
        examples("bumblelyzer").forEach(recipe -> stacks(recipe, "inputs", missing));
        assertEquals(Map.of(), missing);
        assertTrue(BumblelyzerRecipes.BUMBLELYZER.accepts(null, honey));
        assertTrue(BumblelyzerRecipes.BUMBLELYZER.accepts(null, MaterialItemLookup.stack("plateTiny", MaterialCatalog.get().material("Paper"), 1)));
        assertFalse(BumblelyzerRecipes.BUMBLELYZER.accepts(null, new ItemStack(Items.PAPER)));
    }
}
