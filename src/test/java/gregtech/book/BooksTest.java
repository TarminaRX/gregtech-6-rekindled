package gregtech.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.machine.storage.DungeonLoot;
import gregtech.recipe.ReferenceRecipes;
import gregtech.registry.GTBooks;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class BooksTest {
    @Test
    void all31AreThereByTheirOldNumbers(MinecraftServer server) {
        List<Integer> numbers = new ArrayList<>();
        for (int color = 0; color < 11; color++) {
            numbers.add(color);
            numbers.add(1000 + color);
        }
        numbers.addAll(List.of(32000, 32001, 32002, 32003, 32004, 32005, 32700, 32765, 32766));
        assertEquals(31, numbers.size());
        for (int number : numbers) assertEquals(1, OldItems.find(GTBooks.ORIGINAL_ID, number).size(), "Book " + number);
        assertEquals(31, OldItems.find(GTBooks.ORIGINAL_ID, OldItems.ANY_META).size());
        assertEquals("gregtech:large_book/purple", key(GTBooks.get(1010)));
        assertEquals("gregtech:book/brown", key(GTBooks.get(8)));
        assertEquals("gregtech:large_material_dictionary", key(GTBooks.get(32003)));
        assertEquals("gregtech:large_book/radiation_symbol", key(GTBooks.get(32005)));
    }

    @Test
    void manualsSayWhatTheOriginalSaysAndLoseNoWord(MinecraftServer server) {
        BookLibrary library = BookLibrary.get();
        JsonObject exported = ReferenceRecipes.read("books.json.gz").getAsJsonObject();
        int manuals = 0;
        for (JsonElement element : exported.getAsJsonArray("manuals")) {
            JsonObject manual = element.getAsJsonObject();
            ItemStack book = GTBooks.manual(manual.get("mapping").getAsString());
            assertTrue(book.is(GTBooks.get(manual.get("meta").getAsInt())));
            WrittenText text = BookText.referenced(book).orElseThrow();
            assertEquals(manual.get("title").getAsString(), text.title());
            assertEquals(manual.get("author").getAsString(), text.author());
            List<String> original = ReferenceRecipes.stream(manual.getAsJsonArray("pages")).map(page -> page.getAsString().replace("¶", "\n")).toList();
            assertEquals(original, text.pages());
            assertSameWords(original, text.shownPages());
            manuals++;
        }
        assertEquals(20, manuals);
        library.dictionaries().keySet().forEach(material -> {
            WrittenText text = BookText.referenced(GTBooks.dictionary(material).orElseThrow()).orElseThrow();
            assertSameWords(text.pages(), text.shownPages());
        });
    }

    /** Every page fits the screen of today, and nothing is lost on the way. */
    private static void assertSameWords(List<String> original, List<String> shown) {
        for (String page : shown) assertTrue(PageLayout.lines(page).size() <= PageLayout.LINES, page);
        // Lines break at spaces, which are left out, or within words that are wider than a page.
        assertEquals(String.join("", original).replaceAll("\\s+", ""), String.join("", shown).replaceAll("\\s+", ""));
    }

    @Test
    void longPagesGoOnOverMorePages() {
        String line = "===================";
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 20; i++) lines.add(line);
        List<String> shown = PageLayout.layOut(List.of(String.join("\n", lines)));
        assertEquals(List.of(String.join("\n", lines.subList(0, 14)), String.join("\n", lines.subList(14, 20))), shown);
        // Nineteen of these are as wide as a page, a word more breaks the line.
        assertEquals(List.of(line), PageLayout.lines(line));
        assertEquals(List.of("a".repeat(19), "a"), PageLayout.lines("a".repeat(20)));
        assertEquals(List.of("a".repeat(10), "b".repeat(10)), PageLayout.lines("a".repeat(10) + " " + "b".repeat(10)));
        assertEquals(List.of("a", "", "b"), PageLayout.lines("a\n\nb\n"));
    }

    @Test
    void tooltipsNameTitleAndAuthor(MinecraftServer server) {
        ItemStack steam = GTBooks.manual("Manual_Steam");
        List<Component> lines = new ArrayList<>();
        steam.getItem().appendHoverText(steam, Item.TooltipContext.EMPTY, lines, TooltipFlag.NORMAL);
        assertEquals("item.gregtech.book.bronze_emblem.tooltip", ((TranslatableContents) lines.get(0).getContents()).getKey());
        assertEquals("Steam Manual", lines.get(1).getString());
        assertEquals(List.of("GregTech Thermodynamics"), List.of(((TranslatableContents) lines.get(2).getContents()).getArgs()));

        List<Component> empty = new ArrayList<>();
        new ItemStack(GTBooks.get(3)).getItem().appendHoverText(new ItemStack(GTBooks.get(3)), Item.TooltipContext.EMPTY, empty, TooltipFlag.NORMAL);
        assertEquals(BookItem.TOOLTIP + ".empty", ((TranslatableContents) empty.getFirst().getContents()).getKey());
    }

    @Test
    void dictionariesExistForEveryMaterialThatHasOne(MinecraftServer server) {
        assertEquals(843, BookLibrary.get().dictionaries().size());
        ItemStack iron = GTBooks.dictionary("Iron").orElseThrow();
        assertTrue(iron.is(GTBooks.get(32002)));
        assertEquals("Iron", BookText.coverOf(iron).orElseThrow().title());
        assertEquals("Material Dictionary Foundation", BookText.coverOf(iron).orElseThrow().author());
        assertTrue(GTBooks.dictionary("Wood").isPresent());
        assertFalse(GTBooks.dictionary("Advanced").isPresent());
        long large = BookLibrary.get().dictionaries().values().stream().filter(book -> book.meta() == 32003).count();
        assertEquals(Set.of(32002, 32003), Set.copyOf(BookLibrary.get().dictionaries().values().stream().map(BookLibrary.Dictionary::meta).toList()));
        assertTrue(large > 0);
    }

    @Test
    void lecternsTurnEveryPageOfAManual(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
            ItemStack manual = GTBooks.manual("Manual_Reactors");
            assertTrue(manual.is(net.minecraft.tags.ItemTags.LECTERN_BOOKS));
            assertTrue(LecternBlock.tryPlaceBook(null, site.level, pos, site.level.getBlockState(pos), manual.copy()));
            LecternBlockEntity lectern = (LecternBlockEntity) site.level.getBlockEntity(pos);
            // On the first of many pages. Without a count of pages, a lectern thinks it is on the last.
            assertTrue(lectern.hasBook());
            assertEquals(1, lectern.getRedstoneSignal());
            assertTrue(BookText.shownPageCount(manual).orElseThrow() >= 133);
        });
    }

    @Test
    void writtenBooksOfPlayersShowTheirOwnTitle(MinecraftServer server) {
        ItemStack book = new ItemStack(GTBooks.get(4));
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Diary"), "Steve", 0,
                List.of(Filterable.passThrough(Component.literal("Day one"))), true));
        assertEquals(new BookText.Cover("Diary", "Steve"), BookText.coverOf(book).orElseThrow());
        assertTrue(BookText.shownPages(book).isEmpty(), "Minecraft shows those itself");
        assertFalse(BookText.coverOf(new ItemStack(Items.BOOK)).isPresent());
    }

    @Test
    void chestsOfBooksHoldReadableBooks(MinecraftServer server) {
        ServerLevel level = TestLevels.overworld(server);
        Set<String> found = new TreeSet<>();
        for (String kind : List.of("gt.books", "gt.matdicts")) {
            for (int chest = 0; chest < 50; chest++) {
                for (ItemStack book : DungeonLoot.roll(level, BlockPos.ZERO, DungeonLoot.byOldName().get(kind).table(), 0)) {
                    assertTrue(GTBooks.isBook(book), book.toString());
                    found.add(BookText.coverOf(book).orElseThrow(() -> new AssertionError(book.getComponentsPatch().toString())).title());
                }
            }
        }
        assertTrue(found.contains("Steam Manual"), found.toString());
        assertTrue(found.size() > 30, found.toString());
    }

    @Test
    void dustyBooksBecomeReadableBooks(MinecraftServer server) {
        for (int dusty : List.of(GTBooks.DUSTY_GUIDE_BOOK, GTBooks.DUSTY_MATERIAL_DICTIONARY)) {
            TestSite.on(server, site -> {
                site.level.setBlockAndUpdate(site.center(), Blocks.STONE.defaultBlockState());
                ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(GTBooks.get(dusty), 2));
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
                List<ItemEntity> dropped = site.itemsDroppedBy(() -> player.gameMode.useItemOn(player, site.level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit));
                assertEquals(1, player.getMainHandItem().getCount());
                assertEquals(1, dropped.size());
                ItemStack book = dropped.getFirst().getItem();
                assertTrue(BookText.coverOf(book).isPresent(), book.toString());
                assertEquals(dusty == GTBooks.DUSTY_MATERIAL_DICTIONARY, book.get(GTBooks.BOOK.get()).startsWith(BookLibrary.DICTIONARY));
                assertEquals(site.center().above(), dropped.getFirst().blockPosition());
            });
        }
        assertEquals(List.of(GTBooks.get(32002), GTBooks.get(32003)), ((LootBookItem) GTBooks.get(GTBooks.DUSTY_MATERIAL_DICTIONARY)).examples().stream()
                .map(ItemStack::getItem).toList());
    }

    private static String key(Item item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
