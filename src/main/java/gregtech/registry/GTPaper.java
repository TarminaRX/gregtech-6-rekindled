package gregtech.registry;

import gregtech.GregTech;
import gregtech.item.PaperItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What printers write on and scanners read: pages of a book, blueprints of crafting recipes, and canvases with the picture
 * of a block. {@code import_paper_textures.py} reads the numbers and paths below.
 */
public final class GTPaper {
    private static final int FIRST_CANVAS = 7030;
    private static final int LAST_COLOR = DyeColor.values().length - 1;

    /**
     * @param id      damage value in the original's "gt.multiitem.randomtools"
     * @param tooltip what it is for, or empty
     */
    public record Entry(int id, DeferredItem<PaperItem> item, String name, String tooltip) implements ItemLike {
        /** How much paper it is made of. */
        public int sheets() {
            return item == PRINTED_PAGES.item ? 3 : item == MANY_PRINTED_PAGES.item ? 6 : 1;
        }

        @Override
        public Item asItem() {
            return item.get();
        }
    }

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GregTech.MOD_ID);
    private static final Map<Integer, Entry> BY_ID = new LinkedHashMap<>();

    public static final Entry PRINTED_PAGES = paper(7002, "printed_pages", "Printed Pages", "");
    /** Those of a book with more than 50 pages. */
    public static final Entry MANY_PRINTED_PAGES = paper(7003, "many_printed_pages", "Many Printed Pages", "");
    public static final Entry EMPTY_BLUEPRINT = paper(7010, "blueprint/empty", "Empty Blueprint", "Place in Blueprint Slot and Shiftclick it, to assign Recipe");
    /** The recipe is {@link gregtech.item.UsbData}, as on a stick. */
    public static final Entry BLUEPRINT = paper(7011, "blueprint/used", "Blueprint", "Blueprint containing a Crafting Recipe");
    /** The picture is {@link gregtech.item.UsbData}, as on a stick. Without it they are blank. */
    private static final Map<DyeColor, Entry> CANVASES = canvases();

    private GTPaper() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(GTPaper::addToCreativeTab);
    }

    /** All of them by their damage values in the original. */
    public static Map<Integer, Entry> byId() {
        return Collections.unmodifiableMap(BY_ID);
    }

    public static Entry canvas(DyeColor color) {
        return CANVASES.get(color);
    }

    public static boolean isCanvas(ItemStack stack) {
        return CANVASES.values().stream().anyMatch(canvas -> stack.is(canvas.item));
    }

    private static Map<DyeColor, Entry> canvases() {
        Map<DyeColor, Entry> canvases = new EnumMap<>(DyeColor.class);
        // The original counts colours from black to white.
        for (int number = 0; number <= LAST_COLOR; number++) {
            DyeColor color = DyeColor.byId(LAST_COLOR - number);
            canvases.put(color, paper(FIRST_CANVAS + number, "canvas/" + color.getName(), nameOf(color) + " Canvas", "Can be used together with the Obscurator"));
        }
        return canvases;
    }

    private static String nameOf(DyeColor color) {
        return String.join(" ", List.of(color.getName().split("_")).stream().map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).toList());
    }

    private static Entry paper(int id, String path, String name, String tooltip) {
        Entry entry = new Entry(id, ITEMS.register(path, () -> new PaperItem(!tooltip.isEmpty())), name, tooltip);
        BY_ID.put(id, entry);
        return entry;
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(GregTech.id("technology"))) BY_ID.values().forEach(event::accept);
    }
}
