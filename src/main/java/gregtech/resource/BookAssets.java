package gregtech.resource;

import com.google.gson.JsonObject;
import gregtech.book.BookItem;
import gregtech.book.BookLibrary;
import gregtech.book.LootBookItem;
import gregtech.registry.GTBooks;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Creates the models and names of the original's books. */
final class BookAssets {
    private BookAssets() {}

    static void addTo(Map<ResourceLocation, String> files) {
        JsonObject names = new JsonObject();
        GTBooks.byId().forEach((id, item) -> {
            ResourceLocation name = item.getId();
            GeneratedPack.addJson(files, name.withPrefix("models/item/"), GeneratedPack.flatItemModel(name.withPrefix("item/")));
            BookLibrary.Item book = BookLibrary.get().items().get(id);
            names.addProperty(item.get().getDescriptionId(), book.name());
            if (!book.tooltip().isEmpty()) names.addProperty(item.get().getDescriptionId() + ".tooltip", book.tooltip());
        });
        names.addProperty("itemGroup.gregtech.books", "GregTech: Books");
        names.addProperty(BookItem.TOOLTIP + ".empty", "This Book is Empty");
        names.addProperty(BookItem.TOOLTIP + ".author", "by %s");
        names.addProperty(LootBookItem.TOOLTIP, "Rightclick this on a Block to loot");
        GeneratedPack.addEnglishNames(files, names);
    }
}
