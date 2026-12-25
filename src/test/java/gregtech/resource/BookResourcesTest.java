package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.machine.storage.shelf.BookLook;
import gregtech.registry.GTBooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Names, pictures, tags and looks on a shelf of the original's books. */
@ExtendWith(EphemeralTestServerProvider.class)
class BookResourcesTest {
    @Test
    void everyBookHasANameAndAPicture(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        BookAssets.addTo(files);
        JsonObject names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        GTBooks.byId().forEach((id, item) -> {
            assertTrue(files.containsKey(item.getId().withPrefix("models/item/").withSuffix(".json")), item.getId().toString());
            assertTrue(names.has(item.get().getDescriptionId()), item.getId().toString());
        });
        assertEquals("Large Book", names.get(GTBooks.get(1004).getDescriptionId()).getAsString());
        assertEquals("With a Radiation Symbol on it", names.get(GTBooks.get(32004).getDescriptionId() + ".tooltip").getAsString());
        assertEquals("Loot: Book about a random Material", names.get(GTBooks.get(32766).getDescriptionId() + ".tooltip").getAsString());
        assertEquals("GregTech: Books", names.get("itemGroup.gregtech.books").getAsString());
    }

    @Test
    void shelvesAndLecternsTakeThem(MinecraftServer server) {
        GTBooks.byId().forEach((id, item) -> {
            ItemStack book = item.toStack();
            assertTrue(book.is(ItemTags.BOOKSHELF_BOOKS), item.getId().toString());
            assertEquals(id < GTBooks.ASPECTONOMICON, book.is(ItemTags.LECTERN_BOOKS), item.getId().toString());
            assertTrue(BookLook.fits(book), item.getId().toString());
        });
        assertEquals(BookLook.YELLOW, BookLook.of(new ItemStack(GTBooks.get(32005))));
        assertEquals(BookLook.THAUMONOMICON, BookLook.of(new ItemStack(GTBooks.get(32700))));
        assertEquals(BookLook.BOOK, BookLook.of(new ItemStack(GTBooks.get(8))));
        assertEquals(BookLook.PURPLE, BookLook.of(new ItemStack(GTBooks.get(1010))));
        assertEquals(BookLook.DUSTY, BookLook.of(new ItemStack(GTBooks.get(32765))));
        assertEquals(BookLook.MATERIAL_DICTIONARY, BookLook.of(new ItemStack(GTBooks.get(32766))));
        assertFalse(BookLook.fits(ItemStack.EMPTY));
    }
}
