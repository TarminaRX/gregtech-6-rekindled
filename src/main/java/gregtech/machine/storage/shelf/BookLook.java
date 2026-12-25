package gregtech.machine.storage.shelf;

import com.google.common.base.Suppliers;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.OldItems;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * How things look in a bookshelf. Whatever has no look does not fit in.
 *
 * <p>Besides books it is paper, records, molds, circuits and a few things to hide or to press.
 */
public enum BookLook {
    /** Nothing is there. */
    NONE(""),
    BOOK("book_vanilla"), ENCHANTED("book_enchanted"),
    BLACK("book_colored", 0x202020), WHITE("book_colored", 0xFFFFFF), RED("book_colored", 0xFF0000), GREEN("book_colored", 0x00FF00),
    BLUE("book_colored", 0x0000FF), CYAN("book_colored", 0x00FFFF), MAGENTA("book_colored", 0xFF00FF), YELLOW("book_colored", 0xFFFF00),
    ORANGE("book_colored", 0xFF8000), PURPLE("book_colored", 0x800080),
    MATERIAL_DICTIONARY("book_matdict"), EMBLEM("book_gt"), THAUMONOMICON("book_thaumonomicon"), DUSTY("book_dusty"), SCROLL("scroll"),
    FOLDER("folder"), RED_FOLDER("folder_red"), GREEN_FOLDER("folder_green"), BLUE_FOLDER("folder_blue"),
    RECORD("record"), FRAME("frame"), CIRCUIT("tablet_computer_metallic"),
    EXTRUDER_SHAPE("extruder_shape"), LOW_HEAT_EXTRUDER_SHAPE("extruder_simple_shape"), HARD_DRIVE("hard_drive"),
    TAPE("tape_white"), DUCT_TAPE("tape_gray"), BRAIN_TAPE("tape_black"),
    /** Closes the gap completely. */
    COBBLESTONE("");

    private static final int NO_COLOR = 0xFFFFFF;
    private static final String BOOKS = "gregtech:gt.multiitem.books";
    private static final int LARGE_BOOKS = 1000;
    private static final int ASPECTONOMICON = 32700;
    private static final Supplier<Map<Item, BookLook>> LOOKS = Suppliers.memoize(BookLook::findAll);
    /** Books that make enchanting stronger. */
    private static final Supplier<List<Item>> BOOKS_TO_READ = Suppliers.memoize(BookLook::findBooks);

    private final String texture;
    private final int color;

    BookLook(String texture) {
        this(texture, NO_COLOR);
    }

    BookLook(String texture, int color) {
        this.texture = texture;
        this.color = color;
    }

    /** The picture of its back or, if that is not what one sees, its side. */
    public String texture(boolean isBack) {
        return this == COBBLESTONE ? "minecraft:block/cobblestone" : "gregtech:block/bookshelf/" + texture + (isBack ? "_back" : "_side");
    }

    public int color() {
        return color;
    }

    public static BookLook of(ItemStack stack) {
        if (stack.isEmpty()) return NONE;
        BookLook look = LOOKS.get().get(stack.getItem());
        if (look != null) return look;
        // Records and wooden buttons of other mods, and those that are newer than the original.
        if (stack.is(Tags.Items.MUSIC_DISCS)) return RECORD;
        if (stack.is(ItemTags.WOODEN_BUTTONS)) return BOOK;
        return stack.is(ItemTags.STONE_BUTTONS) ? ENCHANTED : NONE;
    }

    public static boolean fits(ItemStack stack) {
        return of(stack) != NONE;
    }

    /** Twelve points are as good as a bookshelf of Minecraft. Enchanted books and the Aspectonomicon are worth two. */
    static int enchantingPoints(ItemStack stack) {
        if (stack.is(Items.ENCHANTED_BOOK) || OldItems.find(BOOKS, ASPECTONOMICON).contains(stack.getItem())) return 2;
        return BOOKS_TO_READ.get().contains(stack.getItem()) ? 1 : 0;
    }

    private static final class Table {
        private final Map<Item, BookLook> looks = new HashMap<>();

        void add(BookLook look, Item... items) {
            Arrays.stream(items).forEach(item -> looks.put(item, look));
        }

        /** What does not exist yet gets its look as soon as it does. */
        void addOld(BookLook look, String name, int first, int last) {
            for (int meta = first; meta <= last; meta++) OldItems.find(name, meta).forEach(item -> looks.put(item, look));
        }
    }

    private static Map<Item, BookLook> findAll() {
        Table table = new Table();
        table.add(FOLDER, Items.PAPER, Items.NAME_TAG, Items.MAP);
        table.add(RED_FOLDER, Items.FILLED_MAP);
        table.add(BOOK, Items.BOOK, Items.WRITABLE_BOOK, Items.WRITTEN_BOOK, Items.KNOWLEDGE_BOOK, Items.LEVER);
        table.add(ENCHANTED, Items.ENCHANTED_BOOK, Items.REDSTONE_TORCH);
        table.add(FRAME, Items.ITEM_FRAME, Items.GLOW_ITEM_FRAME, Items.PAINTING);
        table.add(COBBLESTONE, Items.COBBLESTONE);

        BookLook[] colors = {BLACK, WHITE, RED, GREEN, BLUE, CYAN, MAGENTA, YELLOW, BOOK, ORANGE, PURPLE};
        for (int number = 0; number < colors.length; number++) {
            table.addOld(colors[number], BOOKS, number, number);
            table.addOld(colors[number], BOOKS, LARGE_BOOKS + number, LARGE_BOOKS + number);
        }
        table.addOld(EMBLEM, BOOKS, 32000, 32001);
        table.addOld(MATERIAL_DICTIONARY, BOOKS, 32002, 32003);
        // Those with a radiation symbol are yellow on the shelf.
        table.addOld(YELLOW, BOOKS, 32004, 32005);
        table.addOld(THAUMONOMICON, BOOKS, ASPECTONOMICON, ASPECTONOMICON);
        table.addOld(DUSTY, BOOKS, 32765, 32765);
        table.addOld(MATERIAL_DICTIONARY, BOOKS, 32766, 32766);

        table.addOld(RED_FOLDER, OldItems.SMALL_THINGS, 7002, 7003);
        table.addOld(FOLDER, OldItems.SMALL_THINGS, 7010, 7010);
        table.addOld(BLUE_FOLDER, OldItems.SMALL_THINGS, 7011, 7011);
        table.addOld(GREEN_FOLDER, OldItems.SMALL_THINGS, 7030, 7045);
        table.addOld(SCROLL, OldItems.SMALL_THINGS, 7990, 7998);
        table.addOld(BOOK, OldItems.SMALL_THINGS, 9000, 9000);
        table.addOld(TAPE, OldItems.SMALL_THINGS, 12000, 12001);
        table.addOld(DUCT_TAPE, OldItems.SMALL_THINGS, 12002, 12003);
        table.addOld(BRAIN_TAPE, OldItems.SMALL_THINGS, 12008, 12009);
        // Keys can be hidden there.
        table.addOld(BOOK, OldItems.SMALL_THINGS, 30000, 30009);

        table.addOld(EXTRUDER_SHAPE, OldItems.TECHNOLOGICAL, 10000, 10031);
        table.addOld(LOW_HEAT_EXTRUDER_SHAPE, OldItems.TECHNOLOGICAL, 10200, 10231);
        table.addOld(EXTRUDER_SHAPE, OldItems.TECHNOLOGICAL, 10800, 10805);
        table.addOld(EXTRUDER_SHAPE, OldItems.TECHNOLOGICAL, 10896, 10898);
        table.addOld(EXTRUDER_SHAPE, OldItems.TECHNOLOGICAL, 10900, 10907);
        table.addOld(HARD_DRIVE, OldItems.TECHNOLOGICAL, 32001, 32004);
        table.addOld(HARD_DRIVE, OldItems.TECHNOLOGICAL, 32021, 32024);
        table.addOld(CIRCUIT, GTSelectorTags.ORIGINAL_ID, OldItems.ANY_META, OldItems.ANY_META);
        return Map.copyOf(table.looks);
    }

    private static List<Item> findBooks() {
        List<Item> books = new ArrayList<>(List.of(Items.BOOK, Items.WRITABLE_BOOK, Items.WRITTEN_BOOK));
        books.addAll(OldItems.find(BOOKS, OldItems.ANY_META));
        return List.copyOf(books);
    }
}
