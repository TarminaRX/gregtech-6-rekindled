package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.GregTech;
import gregtech.book.BookLibrary;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.registry.GTBooks;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Creates the recipes of the original's books: dictionaries of every material, made with a magnifying glass, and books
 * in eleven colours from paper, from a book of Minecraft, from another book or from printed pages.
 */
final class BookCrafting {
    /** What can lie around the book to write the dictionary of a material, in the original's order. */
    static final List<String> DICTIONARY_FORMS = List.of("gem", "dust", "ingot", "plate", "plateGem", "crushedCentrifuged", "bucket", "chemtube");
    /**
     * Materials of the Aether, the Betweenlands and Railcraft. The original has their dictionaries, but none of its
     * recipes for them is left once it has loaded, although their items are there.
     */
    private static final Set<String> NO_RECIPES = Set.of("Ambrosium", "Zanite", "Octine", "Syrmorite", "Firestone");
    private static final int SMALL_SHEETS = 3;
    private static final int LARGE_SHEETS = 6;
    /** Scraps of the research of magic, from the original's Thaumcraft compatibility. */
    private static final int FIRST_RESEARCH = 7990;
    private static final int LAST_RESEARCH = 7998;

    private BookCrafting() {}

    static void addTo(Map<ResourceLocation, String> files) {
        addDictionaries(files);
        for (int color = 0; color < GTBooks.COLORS.size(); color++) {
            addBooks(files, color, false);
            addBooks(files, color, true);
        }
        addAspectonomicon(files);
    }

    private static void addDictionaries(Map<ResourceLocation, String> files) {
        MaterialCatalog catalog = MaterialCatalog.get();
        BookLibrary.get().dictionaries().keySet().stream().filter(name -> !NO_RECIPES.contains(name)).forEach(name -> {
            Material material = catalog.material(name);
            for (String formName : DICTIONARY_FORMS) {
                MaterialForm form = catalog.form(formName);
                ShapedRecipe.materialItem(form, material).ifPresent(part -> {
                    JsonObject recipe = new ShapedRecipe("LX ", "XBX", " X ").with('L', ShapedRecipe.tag(GTTools.usableAs("magnifying_glass").location()))
                            .with('X', part).with('B', item(Items.WRITABLE_BOOK)).makes(GTBooks.dictionary(name).map(stack -> idOf(stack.getItem())).orElseThrow(), 1);
                    JsonObject components = new JsonObject();
                    components.addProperty(GTBooks.BOOK.getId().toString(), BookLibrary.dictionaryMapping(name));
                    recipe.getAsJsonObject("result").add("components", components);
                    ShapedRecipe.add(files, GregTech.id("material_dictionary/" + snake(name) + "_from_" + snake(formName)), recipe);
                });
            }
        });
    }

    private static void addBooks(Map<ResourceLocation, String> files, int color, boolean isLarge) {
        String colorName = GTBooks.COLORS.get(color);
        Item book = GTBooks.get(color + (isLarge ? GTBooks.LARGE : 0));
        ResourceLocation id = idOf(book);
        JsonObject dye = ShapedRecipe.tag(ResourceLocation.fromNamespaceAndPath("c", "dyes/" + colorName));
        JsonObject leather = ShapedRecipe.tag(Tags.Items.LEATHERS.location());
        String prefix = (isLarge ? "large_book/" : "book/") + colorName;

        ShapedRecipe.add(files, GregTech.id(prefix + "_from_book"), keepingText(id, written(isLarge), dye));
        ItemLike pages = isLarge ? GTPaper.MANY_PRINTED_PAGES : GTPaper.PRINTED_PAGES;
        ShapedRecipe.add(files, GregTech.id(prefix + "_from_printed_pages"), keepingText(id, item(pages.asItem()), leather, dye));
        // The original has no empty large book, so there is no such recipe for it.
        if (!isLarge) ShapedRecipe.add(files, GregTech.id(prefix + "_from_empty_book"), ShapedRecipe.shapeless(id, 1, item(Items.BOOK), dye));
        List<JsonElement> paper = new ArrayList<>(Collections.nCopies(isLarge ? LARGE_SHEETS : SMALL_SHEETS, item(Items.PAPER)));
        paper.add(leather);
        paper.add(dye);
        ShapedRecipe.add(files, GregTech.id(prefix + "_from_paper"), ShapedRecipe.shapeless(id, 1, paper.toArray(JsonElement[]::new)));
    }

    /** All small or all large books that hold a text, as the original's {@code bookWrittenSmall} and {@code bookWrittenBig}. */
    private static JsonArray written(boolean isLarge) {
        JsonArray books = new JsonArray();
        if (!isLarge) books.add(item(Items.WRITTEN_BOOK));
        BookLibrary.get().items().values().stream().filter(book -> book.isWritten() && book.isLarge() == isLarge)
                .forEach(book -> books.add(item(GTBooks.get(book.meta()))));
        return books;
    }

    private static JsonObject keepingText(ResourceLocation result, JsonElement... ingredients) {
        JsonObject recipe = ShapedRecipe.shapeless(result, 1, ingredients);
        recipe.addProperty("type", GTBooks.TEXT_KEEPING_SERIALIZER.getId().toString());
        return recipe;
    }

    /** Waits for the scraps of research, which come with magic. */
    private static void addAspectonomicon(Map<ResourceLocation, String> files) {
        List<JsonElement> scraps = new ArrayList<>();
        for (int id = FIRST_RESEARCH; id <= LAST_RESEARCH; id++) {
            Set<Item> found = OldItems.find(OldItems.SMALL_THINGS, id);
            if (found.isEmpty()) return;
            scraps.add(item(found.iterator().next()));
        }
        ShapedRecipe.add(files, GregTech.id("aspectonomicon"),
                ShapedRecipe.shapeless(idOf(GTBooks.get(GTBooks.ASPECTONOMICON)), 1, scraps.toArray(JsonElement[]::new)));
    }

    private static JsonObject item(Item item) {
        return ShapedRecipe.item(idOf(item));
    }

    private static ResourceLocation idOf(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static String snake(String name) {
        return ResourceNames.toSnakeCase(name);
    }
}
