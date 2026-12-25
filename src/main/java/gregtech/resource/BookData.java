package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.book.BookLibrary;
import gregtech.registry.GTBooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;

import java.util.Map;

/** Creates the recipes and tags of the original's books. */
final class BookData {
    private BookData() {}

    static void addTo(Map<ResourceLocation, String> files) {
        BookCrafting.addTo(files);
        JsonArray all = new JsonArray();
        JsonArray written = new JsonArray();
        GTBooks.byId().forEach((id, item) -> {
            all.add(item.getId().toString());
            if (BookLibrary.get().items().get(id).isWritten()) written.add(item.getId().toString());
        });
        // Chiselled bookshelves take every book, lecterns only those that hold a text.
        TagFiles.add(files, "tags/item/", ItemTags.BOOKSHELF_BOOKS.location(), all);
        TagFiles.add(files, "tags/item/", ItemTags.LECTERN_BOOKS.location(), written);
    }
}
