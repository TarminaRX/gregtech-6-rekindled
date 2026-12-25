package gregtech.book;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Makes the pages of the original fit a book of today. The original drew every line of a page, however many there were.
 * The book screen of today shows 14 lines of 114 pixels and cuts off the rest, so a longer page goes on over as many
 * pages as it needs. Lines break where the screen breaks them, measured with the widths of Minecraft's own font.
 *
 * <p>Server and client lay out the same pages, so that a lectern knows how many there are.
 */
public final class PageLayout {
    /** As in {@code BookViewScreen}. */
    static final int WIDTH = 114;
    static final int LINES = 128 / 9;
    /** Wider than every letter of Minecraft's font, for those that are not in the table. */
    private static final int UNKNOWN = 9;
    private static final int SPACE = 4;
    /** Every printable ASCII character from '!' on, then the others that the original's books use. */
    private static final String MEASURED = "!\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~²–";
    private static final int[] ADVANCES = {2, 4, 6, 6, 6, 6, 2, 4, 4, 4, 6, 2, 6, 2, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 2, 2, 5, 6, 5, 6, 7,
            6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 6, 4, 6, 4, 6, 6, 3,
            6, 6, 6, 6, 6, 5, 6, 6, 2, 6, 5, 3, 6, 6, 6, 6, 6, 6, 6, 4, 6, 6, 6, 6, 6, 6, 4, 2, 4, 7, 5, 7};
    private static final Map<Character, Integer> WIDTHS = widths();

    private PageLayout() {}

    private static Map<Character, Integer> widths() {
        if (MEASURED.length() != ADVANCES.length) throw new IllegalStateException("Every measured character needs a width");
        Map<Character, Integer> widths = new java.util.HashMap<>();
        for (int i = 0; i < ADVANCES.length; i++) widths.put(MEASURED.charAt(i), ADVANCES[i]);
        widths.put(' ', SPACE);
        return Map.copyOf(widths);
    }

    /** The pages of today for the pages of the original. Those that fit stay as they are. */
    public static List<String> layOut(List<String> pages) {
        List<String> shown = new ArrayList<>();
        for (String page : pages) {
            List<String> lines = lines(page);
            if (lines.size() <= LINES) {
                shown.add(page);
                continue;
            }
            for (int first = 0; first < lines.size(); first += LINES) shown.add(String.join("\n", lines.subList(first, Math.min(lines.size(), first + LINES))));
        }
        return shown;
    }

    /** The lines that the screen shows, as Minecraft's {@code StringSplitter.splitLines} makes them. */
    static List<String> lines(String text) {
        List<String> lines = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int split = splitPosition(text, start);
            if (split < 0) {
                lines.add(text.substring(start));
                break;
            }
            lines.add(text.substring(start, split));
            char breaking = text.charAt(split);
            start = breaking == '\n' || breaking == ' ' ? split + 1 : split;
        }
        return lines;
    }

    /** Where the line that starts here ends, or -1 if the rest of the text fits. */
    private static int splitPosition(String text, int start) {
        int width = 0;
        int lastSpace = -1;
        boolean hasWidth = false;
        for (int i = start; i < text.length(); i++) {
            char letter = text.charAt(i);
            if (letter == '\n') return i;
            if (letter == ' ') lastSpace = i;
            int advance = width(letter);
            width += advance;
            if (hasWidth && width > WIDTH) return lastSpace != -1 ? lastSpace : i;
            hasWidth |= advance != 0;
        }
        return -1;
    }

    static int width(char letter) {
        return WIDTHS.getOrDefault(letter, UNKNOWN);
    }
}
