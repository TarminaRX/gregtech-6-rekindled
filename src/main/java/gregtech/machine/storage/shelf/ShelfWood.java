package gregtech.machine.storage.shelf;

import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The planks that bookshelves and bottle crates are made of.
 *
 * @param number   the original's own number for these planks, which it also adds to the numbers of the blocks
 * @param planks   old name of the planks
 * @param meta     their old damage value
 * @param texture  picture of the planks
 */
public record ShelfWood(int number, String name, String planks, int meta, String texture) {
    private static final String VANILLA = "minecraft:planks";
    private static final String OWN = "gregtech:gt.block.planks";
    private static final int WOODS_PER_RANGE = 100;
    /** The first bookshelf for each hundred woods. */
    private static final int[] FIRST_BOOKSHELVES = {7000, 7900, 7800};
    private static final int FIRST_CRATE = 8700;

    private static final Map<Integer, ShelfWood> ALL = new TreeMap<>();

    static {
        String[] vanilla = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
        for (int meta = 0; meta < vanilla.length; meta++) add(meta, vanilla[meta], VANILLA, meta, "minecraft:block/" + vanilla[meta] + "_planks");
        add(6, "rubber", OWN, 0, "gregtech:block/planks/rubber");
        addOwn(7, "maple", 1);
        addOwn(37, "willow", 2);
        addOwn(38, "blue_mahoe", 3);
        addOwn(39, "hazel", 4);
        addOwn(54, "compressed", 8);
        addOwn(55, "wood", 9);
        addOwn(62, "treated", 10);
        add(63, "crate", OWN, 11, "gregtech:block/storage/crate");
        addOwn(97, "cinnamon", 5);
        addOwn(98, "coconut", 6);
        addOwn(99, "rainbowood", 7);
        addOwn(100, "dead", 12);
        addOwn(101, "rotten", 13);
        addOwn(102, "mossy", 14);
        addOwn(103, "frozen", 15);
        add(239, "blue_spruce", OWN + "2", 0, "gregtech:block/bookshelf/planks/blue_spruce");
    }

    private static void addOwn(int number, String name, int meta) {
        add(number, name, OWN, meta, "gregtech:block/bookshelf/planks/" + name);
    }

    private static void add(int number, String name, String planks, int meta, String texture) {
        ALL.put(number, new ShelfWood(number, name, planks, meta, texture));
    }

    /** By their numbers. */
    public static Map<Integer, ShelfWood> all() {
        return Collections.unmodifiableMap(ALL);
    }

    /** The number of its bookshelf in the original. */
    public int bookshelf() {
        return FIRST_BOOKSHELVES[number / WOODS_PER_RANGE] + number % WOODS_PER_RANGE;
    }

    public int bottleCrate() {
        return FIRST_CRATE + number;
    }

    /** The planks themselves, if they exist already. */
    public Optional<Item> item() {
        return OldItems.find(planks, meta).stream().findFirst();
    }
}
