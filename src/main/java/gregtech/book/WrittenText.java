package gregtech.book;

import java.util.List;

/**
 * What a book says.
 *
 * @param pages as the original writes them, with line breaks. {@link PageLayout} makes them fit a page of today
 */
public record WrittenText(String title, String author, List<String> pages) {
    public WrittenText {
        pages = List.copyOf(pages);
    }

    /** As many pages as it takes to show every word. */
    public List<String> shownPages() {
        return PageLayout.layOut(pages);
    }
}
