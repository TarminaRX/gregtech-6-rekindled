package gregtech.registry;

import com.mojang.serialization.Codec;
import gregtech.GregTech;
import gregtech.book.BookItem;
import gregtech.book.BookLibrary;
import gregtech.book.LootBookItem;
import gregtech.book.TextKeepingRecipe;
import gregtech.item.DescribedItem;
import gregtech.material.MaterialAmount;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Registers the 31 books of the original's {@code gt.multiitem.books}: small and large ones in eleven colours, with a
 * bronze emblem or a radiation symbol, material dictionaries, the Aspectonomicon and two dusty books of loot.
 *
 * <p>What a book says is not stored in it. It carries the name of its text in {@link #BOOK}, as {@code Manual_Steam} or
 * {@code Material_Dictionary_Iron}, and {@link BookLibrary} knows the rest. Loot tables can give a manual with
 * {@code "minecraft:set_components"} and {@code {"gregtech:book": "Manual_Steam"}}. A book that a player wrote and dyed
 * keeps the text of Minecraft's written book.
 *
 * <p>The identifiers end up in saved worlds. Changing them breaks those worlds.
 */
public final class GTBooks {
    public static final String ORIGINAL_ID = GregTech.MOD_ID + ":gt.multiitem.books";
    /** In the original's order of damage values. */
    public static final List<String> COLORS = List.of("black", "white", "red", "green", "blue", "cyan", "magenta", "yellow", "brown", "orange", "purple");
    public static final int LARGE = 1000;
    public static final int BRONZE_EMBLEM = 32_000;
    public static final int MATERIAL_DICTIONARY = 32_002;
    public static final int RADIATION_SYMBOL = 32_004;
    public static final int ASPECTONOMICON = 32_700;
    public static final int DUSTY_GUIDE_BOOK = 32_765;
    public static final int DUSTY_MATERIAL_DICTIONARY = 32_766;
    /** What dusty books turn into, by the names of the original's kinds of treasure. */
    public static final ResourceKey<LootTable> BOOK_LOOT = ResourceKey.create(Registries.LOOT_TABLE, GregTech.id("chests/books"));
    public static final ResourceKey<LootTable> DICTIONARY_LOOT = ResourceKey.create(Registries.LOOT_TABLE, GregTech.id("chests/matdicts"));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, GregTech.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GregTech.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, GregTech.MOD_ID);
    private static final Map<Integer, DeferredItem<Item>> BY_ID = new LinkedHashMap<>();
    /** Not in the creative tab of the original. */
    private static final Set<Integer> HIDDEN = Set.of(BRONZE_EMBLEM, BRONZE_EMBLEM + 1, MATERIAL_DICTIONARY, MATERIAL_DICTIONARY + 1, RADIATION_SYMBOL,
            RADIATION_SYMBOL + 1);

    /** The name of the text of a book, such as {@code Manual_Steam}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BOOK = COMPONENTS.registerComponentType("book",
            builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** Dyeing a book and binding printed pages keep the text. */
    public static final DeferredHolder<RecipeSerializer<?>, TextKeepingRecipe.Serializer> TEXT_KEEPING_SERIALIZER =
            SERIALIZERS.register("text_keeping_shapeless", TextKeepingRecipe.Serializer::new);

    static {
        BookLibrary.get().items().values().forEach(book -> BY_ID.put(book.meta(), ITEMS.register(pathOf(book.meta()), () -> switch (book.meta()) {
            case ASPECTONOMICON -> new DescribedItem();
            case DUSTY_GUIDE_BOOK -> new LootBookItem(BOOK_LOOT, List.of(BRONZE_EMBLEM, BRONZE_EMBLEM + 1, RADIATION_SYMBOL, RADIATION_SYMBOL + 1));
            case DUSTY_MATERIAL_DICTIONARY -> new LootBookItem(DICTIONARY_LOOT, List.of(MATERIAL_DICTIONARY, MATERIAL_DICTIONARY + 1));
            default -> new BookItem(!book.tooltip().isEmpty());
        })));
        TABS.register("books", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gregtech.books"))
                .icon(() -> BY_ID.get(BRONZE_EMBLEM).toStack())
                .displayItems((parameters, output) -> {
                    BY_ID.forEach((id, item) -> {
                        if (!HIDDEN.contains(id)) output.accept(item);
                    });
                    // As the original shows them among its fluids, for the recipe viewer.
                    BookLibrary.get().manuals().keySet().forEach(mapping -> output.accept(manual(mapping)));
                    BookLibrary.get().dictionaries().keySet().forEach(material -> output.accept(dictionary(material).orElseThrow()));
                })
                .build());
    }

    private GTBooks() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        TABS.register(modBus);
    }

    /** All 31 by their damage values in the original. */
    public static Map<Integer, DeferredItem<Item>> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    public static Item get(int id) {
        DeferredItem<Item> item = BY_ID.get(id);
        if (item == null) throw new IllegalArgumentException("No book " + id);
        return item.get();
    }

    /** What each is made of: paper, and a little bronze or technetium in the emblems. */
    public static Map<Item, List<MaterialAmount>> contents() {
        Map<Item, List<MaterialAmount>> contents = new LinkedHashMap<>();
        BY_ID.forEach((id, item) -> contents.put(item.get(), BookLibrary.get().items().get(id).contents()));
        return contents;
    }

    public static boolean isBook(ItemStack stack) {
        return BY_ID.values().stream().anyMatch(stack::is);
    }

    /** A manual of the original by the name of its text, in the book that the original puts it in. */
    public static ItemStack manual(String mapping) {
        BookLibrary.Manual manual = BookLibrary.get().manuals().get(mapping);
        if (manual == null) throw new IllegalArgumentException("No manual " + mapping);
        return manual(mapping, manual.meta());
    }

    /** A manual in another book. */
    public static ItemStack manual(String mapping, int book) {
        if (!BookLibrary.get().manuals().containsKey(mapping)) throw new IllegalArgumentException("No manual " + mapping);
        ItemStack stack = new ItemStack(get(book));
        stack.set(BOOK.get(), mapping);
        return stack;
    }

    /** The dictionary of a material, if it has one. */
    public static Optional<ItemStack> dictionary(String material) {
        BookLibrary.Dictionary dictionary = BookLibrary.get().dictionaries().get(material);
        if (dictionary == null) return Optional.empty();
        ItemStack stack = new ItemStack(get(dictionary.meta()));
        stack.set(BOOK.get(), BookLibrary.dictionaryMapping(material));
        return Optional.of(stack);
    }

    /** Colours are a folder, and large books have a folder of their own. */
    static String pathOf(int id) {
        String size = id >= LARGE && id < LARGE + COLORS.size() || id >= BRONZE_EMBLEM && id % 2 == 1 && id <= RADIATION_SYMBOL + 1 ? "large_" : "";
        if (id % LARGE < COLORS.size() && id < BRONZE_EMBLEM) return size + "book/" + COLORS.get(id % LARGE);
        return switch (id) {
            case BRONZE_EMBLEM, BRONZE_EMBLEM + 1 -> size + "book/bronze_emblem";
            case MATERIAL_DICTIONARY, MATERIAL_DICTIONARY + 1 -> size + "material_dictionary";
            case RADIATION_SYMBOL, RADIATION_SYMBOL + 1 -> size + "book/radiation_symbol";
            case ASPECTONOMICON -> "aspectonomicon";
            case DUSTY_GUIDE_BOOK -> "dusty_guide_book";
            case DUSTY_MATERIAL_DICTIONARY -> "dusty_material_dictionary";
            default -> throw new IllegalArgumentException("No name for book " + id);
        };
    }
}
