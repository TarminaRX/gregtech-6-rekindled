package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.book.BookText;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.recipe.Crafting;
import gregtech.recipe.Growth;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBooks;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Compares the recipes of books with the exported ones, and crafts with them. */
@ExtendWith(EphemeralTestServerProvider.class)
class BookCraftingTest {
    private static final List<MaterialForm> LONGEST_NAMES_FIRST = MaterialCatalog.get().forms().stream()
            .sorted(Comparator.comparing((MaterialForm form) -> form.name().length()).reversed()).toList();

    @Test
    void dictionariesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BookCrafting.addTo(files);
        Set<String> made = new TreeSet<>();
        files.forEach((file, content) -> {
            if (!file.getPath().startsWith("recipe/material_dictionary/")) return;
            JsonObject recipe = JsonParser.parseString(content).getAsJsonObject();
            JsonObject result = recipe.getAsJsonObject("result");
            String mapping = result.getAsJsonObject("components").get(GTBooks.BOOK.getId().toString()).getAsString();
            JsonObject x = recipe.getAsJsonObject("key").getAsJsonObject("X");
            String part = x.has("tag") ? x.get("tag").getAsString() : x.get("item").getAsString();
            made.add(mapping + " " + result.get("id").getAsString() + " " + part);
        });

        Set<String> expected = new TreeSet<>();
        Map<String, Integer> waiting = new TreeMap<>();
        for (JsonObject recipe : ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output")
                && recipe.getAsJsonObject("output").get("item").getAsString().equals(GTBooks.ORIGINAL_ID) && recipe.get("type").getAsString().equals("shaped"))) {
            List<JsonElement> inputs = ReferenceRecipes.stream(recipe.getAsJsonArray("inputs")).toList();
            assertEquals("craftingToolMagnifyingGlass", inputs.get(0).getAsJsonObject().get("ore").getAsString());
            assertEquals("minecraft:writable_book", inputs.get(4).getAsJsonObject().get("item").getAsString());
            String ore = inputs.get(1).getAsJsonObject().get("ore").getAsString();
            MaterialForm form = LONGEST_NAMES_FIRST.stream().filter(candidate -> ore.startsWith(candidate.name())).findFirst().orElseThrow();
            String material = ore.substring(form.name().length());
            JsonObject output = recipe.getAsJsonObject("output");
            String mapping = output.get("nbt").getAsString().replaceAll(".*book:\"([^\"]+)\".*", "$1");
            String book = BuiltInRegistries.ITEM.getKey(GTBooks.get(output.get("meta").getAsInt())).toString();
            var part = ShapedRecipe.materialItem(form, MaterialCatalog.get().material(material));
            if (part.isEmpty()) {
                waiting.merge(form.name(), 1, Integer::sum);
                continue;
            }
            expected.add(mapping + " " + book + " " + (part.get().has("tag") ? part.get().get("tag") : part.get().get("item")).getAsString());
        }
        Set<String> missing = new TreeSet<>(expected);
        missing.removeAll(made);
        Set<String> extra = new TreeSet<>(made);
        extra.removeAll(expected);
        assertEquals(Set.of(), missing, "Missing");
        assertEquals(Set.of(), extra, "Not in the original");
        // The original has one of them twice.
        Growth.check(Map.of("bucket", 3, "dust", 1, "ingot", 10, "plate", 6), waiting, 2692, expected.size());
    }

    @Test
    void booksInElevenColoursAreThoseOfTheOriginal(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BookCrafting.addTo(files);
        long colored = files.keySet().stream().filter(file -> file.getPath().matches("recipe/(large_)?book/.*")).count();
        long exported = ReferenceRecipes.readMatching("crafting.json.gz", recipe -> recipe.has("output")
                && recipe.getAsJsonObject("output").get("item").getAsString().equals(GTBooks.ORIGINAL_ID)
                && recipe.getAsJsonObject("output").get("meta").getAsInt() < GTBooks.BRONZE_EMBLEM).size();
        assertEquals(11 * 4 + 11 * 3, exported);
        assertEquals(exported, colored);
    }

    @Test
    void dyeingAndBindingKeepTheText(MinecraftServer server) {
        ItemStack written = new ItemStack(Items.WRITTEN_BOOK);
        written.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Diary"), "Alex", 0,
                List.of(Filterable.passThrough(Component.literal("Day one"))), true));
        ItemStack red = Crafting.craft(server, 2, 1, written, new ItemStack(Items.RED_DYE));
        assertTrue(red.is(GTBooks.get(2)), red.toString());
        assertEquals("Diary", BookText.coverOf(red).orElseThrow().title());

        ItemStack blue = Crafting.craft(server, 2, 1, GTBooks.manual("Manual_Steam"), new ItemStack(Items.BLUE_DYE));
        assertTrue(blue.is(GTBooks.get(4)));
        assertEquals("Steam Manual", BookText.coverOf(blue).orElseThrow().title());

        ItemStack pages = new ItemStack(GTPaper.MANY_PRINTED_PAGES);
        pages.set(GTBooks.BOOK.get(), "Manual_Reactors");
        ItemStack bound = Crafting.craft(server, 3, 1, pages, new ItemStack(Items.LEATHER), new ItemStack(Items.ORANGE_DYE));
        assertTrue(bound.is(GTBooks.get(1009)));
        assertEquals("Fission Reactor Manual", BookText.coverOf(bound).orElseThrow().title());

        ItemStack empty = Crafting.craft(server, 2, 1, new ItemStack(Items.BOOK), new ItemStack(Items.BLACK_DYE));
        assertTrue(empty.is(GTBooks.get(0)) && BookText.coverOf(empty).isEmpty());
        ItemStack paper = new ItemStack(Items.PAPER);
        ItemStack large = Crafting.craft(server, 3, 3, paper, paper, paper, paper, paper, paper, new ItemStack(Items.LEATHER), new ItemStack(Items.PURPLE_DYE),
                ItemStack.EMPTY);
        assertTrue(large.is(GTBooks.get(1010)));
    }

    @Test
    void aMagnifyingGlassWritesTheDictionary(MinecraftServer server) {
        ItemStack glass = GTTools.MAGNIFYING_GLASS.get().create(ToolMaterials.of("Glass", "Wood"));
        ItemStack ingot = MaterialItemLookup.stack("ingot", MaterialCatalog.get().material("Iron"), 1);
        ItemStack none = ItemStack.EMPTY;
        ItemStack dictionary = Crafting.craft(server, 3, 3, glass, ingot, none, ingot, new ItemStack(Items.WRITABLE_BOOK), ingot, none, ingot, none);
        assertEquals(GTBooks.dictionary("Iron").orElseThrow().getComponentsPatch(), dictionary.getComponentsPatch());
        assertTrue(dictionary.is(GTBooks.get(GTBooks.MATERIAL_DICTIONARY)));
    }
}
