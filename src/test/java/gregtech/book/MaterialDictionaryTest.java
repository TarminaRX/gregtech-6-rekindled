package gregtech.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gregtech.recipe.ReferenceRecipes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Writes every dictionary and compares it with what the original writes when somebody opens one. */
class MaterialDictionaryTest {
    /** The original leaves out pages of this length or more. */
    private static final int TOO_LONG = 256;

    @Test
    void everyDictionarySaysWhatTheOriginalSays() {
        BookLibrary library = BookLibrary.get();
        Map<String, String> different = new TreeMap<>();
        int count = 0;
        for (JsonElement element : ReferenceRecipes.read("book-dictionaries.json.gz").getAsJsonArray()) {
            JsonObject expected = element.getAsJsonObject();
            String material = expected.get("material").getAsString();
            WrittenText written = library.find(BookLibrary.dictionaryMapping(material)).orElseThrow();
            assertEquals(expected.get("title").getAsString(), written.title(), material);
            assertEquals(expected.get("author").getAsString(), written.author(), material);
            List<String> pages = new ArrayList<>(written.pages());
            pages.removeIf(page -> page.length() >= TOO_LONG);
            List<String> original = ReferenceRecipes.stream(expected.getAsJsonArray("pages")).map(JsonElement::getAsString).toList();
            if (!original.equals(pages)) different.put(material, firstDifference(original, pages));
            count++;
        }
        assertEquals(library.dictionaries().size(), count);
        assertEquals(Map.of(), different, different.size() + " differ");
    }

    private static String firstDifference(List<String> expected, List<String> actual) {
        for (int i = 0; i < Math.max(expected.size(), actual.size()); i++) {
            String left = i < expected.size() ? expected.get(i) : "<none>";
            String right = i < actual.size() ? actual.get(i) : "<none>";
            if (!left.equals(right)) return "page " + i + ": " + left + " | " + right;
        }
        return "";
    }
}
