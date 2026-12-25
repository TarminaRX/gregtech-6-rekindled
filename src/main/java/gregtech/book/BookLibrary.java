package gregtech.book;

import com.google.common.base.Suppliers;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import gregtech.material.MaterialAmount;
import gregtech.material.ProcessingStep;
import gregtech.material.ReferenceDataLoader;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The books of the original, from {@code reference/books.json.gz}: its items, its manuals with every page, and what
 * material dictionaries need beyond the materials themselves. No Minecraft classes, so tests need no game.
 */
public final class BookLibrary {
    /** The mappings of dictionaries start with this, followed by the name of the material. */
    public static final String DICTIONARY = "Material_Dictionary_";
    /** Stands for a line break in the original's texts. */
    private static final String OLD_LINE_BREAK = "¶";

    /**
     * @param meta  damage value in {@code gt.multiitem.books}
     * @param look  how a bookshelf shows it, by the original's number
     * @param ores  the original's OreDictionary names for it
     * @param contents what it is made of, for smelters and mortars
     */
    public record Item(int meta, String name, String tooltip, int look, List<String> ores, List<MaterialAmount> contents) {
        public boolean isWritten() {
            return ores.stream().anyMatch(ore -> ore.startsWith("bookWritten"));
        }

        public boolean isLarge() {
            return ores.contains("bookWrittenBig");
        }
    }

    /**
     * @param mapping what stacks of it carry, such as {@code Manual_Steam}
     * @param meta    the item it comes in
     * @param pages   all of them, also those of 256 characters or more that the original leaves out. There are none
     */
    public record Manual(String mapping, String title, String author, int meta, List<String> pages) {}

    public record Enchantments(List<String> tools, List<String> weapons, List<String> ammo, List<String> ranged, List<String> fishing,
                               List<String> armors) {
        List<List<String>> all() {
            return List.of(tools, weapons, ammo, ranged, fishing, armors);
        }
    }

    /**
     * What a dictionary needs that {@code materials.json} does not have.
     *
     * @param meta            {@code 32002} for a small book, {@code 32003} for a large one
     * @param aspects         as the book writes them, such as {@code 2x Metallum}
     * @param alloyReferences the materials with mixtures that contain this one, in the original's order
     */
    public record Dictionary(String material, int meta, List<String> descriptions, List<String> aspects, Enchantments enchantments,
                             List<String> alloyReferences) {}

    /** A flag of materials with its long English name, in one of the groups that dictionaries list. */
    public record Tag(String group, String name, @SerializedName("long") String longName) {}

    /** A material in the order of the original's map of all of them, with the number that orders its hash sets. */
    public record Order(String name, int hash) {}

    /**
     * A material that only the original's map of all materials has, but that becomes one with a dictionary.
     *
     * @param targets only those that lead to a material with a dictionary
     */
    public record OtherSource(String name, String displayName, Map<ProcessingStep, MaterialAmount> targets) {}

    /** The order of the original's hash set of what becomes a material in a step, where it decides between equal amounts. */
    public record SourceOrder(String material, ProcessingStep step, List<String> names) {}

    private record Contents(List<Item> items, List<Manual> manuals, List<Dictionary> dictionaries, List<Tag> tags, List<Order> materialOrder,
                            List<OtherSource> otherSources, List<SourceOrder> sourceOrders) {}

    private static final Supplier<BookLibrary> INSTANCE = Suppliers.memoize(BookLibrary::load);

    private final Contents contents;
    private final Map<Integer, Item> items;
    private final Map<String, Manual> manuals;
    private final Map<String, Dictionary> dictionaries;
    private final Map<String, OtherSource> otherSources;
    private final Map<String, List<String>> sourceOrders;

    private BookLibrary(Contents contents) {
        this.contents = contents;
        items = byKey(contents.items, Item::meta);
        manuals = byKey(contents.manuals.stream().map(BookLibrary::withLineBreaks).toList(), Manual::mapping);
        dictionaries = byKey(contents.dictionaries, Dictionary::material);
        otherSources = byKey(contents.otherSources, OtherSource::name);
        sourceOrders = contents.sourceOrders.stream().collect(Collectors.toMap(order -> order.material + " " + order.step, SourceOrder::names));
    }

    public static BookLibrary get() {
        return INSTANCE.get();
    }

    private static BookLibrary load() {
        return new BookLibrary(ReferenceDataLoader.read("books.json.gz", new TypeToken<Contents>() {}));
    }

    private static <K, V> Map<K, V> byKey(List<V> values, Function<V, K> key) {
        return values.stream().collect(Collectors.toMap(key, value -> value, (first, second) -> first, LinkedHashMap::new));
    }

    private static Manual withLineBreaks(Manual manual) {
        return new Manual(manual.mapping, manual.title, manual.author, manual.meta, manual.pages.stream().map(BookLibrary::withLineBreaks).toList());
    }

    /** The original turns these into line breaks when it writes a book. */
    static String withLineBreaks(String text) {
        return text.replace(OLD_LINE_BREAK, "\n");
    }

    /** All 31 by their damage values. */
    public Map<Integer, Item> items() {
        return items;
    }

    /** In the original's order. */
    public Map<String, Manual> manuals() {
        return manuals;
    }

    /** Materials with a dictionary, in the original's order. */
    public Map<String, Dictionary> dictionaries() {
        return dictionaries;
    }

    public List<Tag> tags() {
        return contents.tags;
    }

    public List<Order> materialOrder() {
        return contents.materialOrder;
    }

    public Map<String, OtherSource> otherSources() {
        return otherSources;
    }

    /** Empty where it does not matter. */
    public Optional<List<String>> sourceOrder(String material, ProcessingStep step) {
        return Optional.ofNullable(sourceOrders.get(material + " " + step));
    }

    /** The mapping of the dictionary of a material. */
    public static String dictionaryMapping(String material) {
        return DICTIONARY + material;
    }

    /** What a book with this mapping says, whatever item it is. Dictionaries are written when they are asked for. */
    public Optional<WrittenText> find(String mapping) {
        Manual manual = manuals.get(mapping);
        if (manual != null) return Optional.of(new WrittenText(manual.title, manual.author, manual.pages));
        if (!mapping.startsWith(DICTIONARY)) return Optional.empty();
        Dictionary dictionary = dictionaries.get(mapping.substring(DICTIONARY.length()));
        return dictionary == null ? Optional.empty() : Optional.of(MaterialDictionary.write(dictionary));
    }
}
