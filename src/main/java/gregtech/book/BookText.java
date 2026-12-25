package gregtech.book;

import gregtech.registry.GTBooks;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * What a stack says: a text of the original by its name, or what a player wrote. Books, printed pages, and what a
 * scanner wrote on a stick all carry one of the two.
 */
public final class BookText {
    /** The original leaves out pages of this length or more, and counts the others. */
    private static final int TOO_LONG = 256;

    /** Opens a book on a client. A dedicated server has nobody to show it to. */
    private static volatile Consumer<ItemStack> reader = stack -> {};

    /** Title and author, as tooltips and machines need them. */
    public record Cover(String title, String author) {}

    private BookText() {}

    public static void setReader(Consumer<ItemStack> opener) {
        reader = opener;
    }

    static void read(ItemStack stack) {
        reader.accept(stack);
    }

    /** The text of the original that it carries. */
    public static Optional<WrittenText> referenced(ItemStack stack) {
        String mapping = stack.get(GTBooks.BOOK.get());
        return mapping == null ? Optional.empty() : BookLibrary.get().find(mapping);
    }

    public static Optional<WrittenText> referenced(DataComponentPatch components) {
        Optional<? extends String> mapping = components.get(GTBooks.BOOK.get());
        return mapping == null || mapping.isEmpty() ? Optional.empty() : BookLibrary.get().find(mapping.get());
    }

    public static Optional<Cover> coverOf(ItemStack stack) {
        Optional<WrittenText> text = referenced(stack);
        if (text.isPresent()) return text.map(found -> new Cover(found.title(), found.author()));
        return coverOf(stack.get(DataComponents.WRITTEN_BOOK_CONTENT));
    }

    public static Optional<Cover> coverOf(DataComponentPatch components) {
        Optional<WrittenText> text = referenced(components);
        if (text.isPresent()) return text.map(found -> new Cover(found.title(), found.author()));
        Optional<? extends WrittenBookContent> written = components.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return written == null || written.isEmpty() ? Optional.empty() : coverOf(written.get());
    }

    private static Optional<Cover> coverOf(WrittenBookContent written) {
        if (written == null || written.title().raw().isEmpty()) return Optional.empty();
        return Optional.of(new Cover(written.title().raw(), written.author()));
    }

    /** How many pages the original counts, which decides between a small and a large book. */
    public static int originalPageCount(DataComponentPatch components) {
        Optional<WrittenText> text = referenced(components);
        if (text.isPresent()) return (int) text.get().pages().stream().filter(page -> page.length() < TOO_LONG).count();
        Optional<? extends WrittenBookContent> written = components.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return written == null || written.isEmpty() ? 0 : written.get().pages().size();
    }

    /** The pages that a screen shows of a text of the original, or empty if it carries none. */
    public static Optional<List<Component>> shownPages(ItemStack stack) {
        return referenced(stack).map(text -> text.shownPages().stream().<Component>map(Component::literal).toList());
    }

    /** For lecterns, which count pages on the server. */
    public static Optional<Integer> shownPageCount(ItemStack stack) {
        return referenced(stack).map(text -> text.shownPages().size());
    }
}
