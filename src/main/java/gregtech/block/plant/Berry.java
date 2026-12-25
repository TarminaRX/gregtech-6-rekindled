package gregtech.block.plant;

import gregtech.material.MatterState;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * What grows on bushes, with the colours from the original's {@code BushesGT}.
 *
 * @param bush     colour of the leaves
 * @param bloom    of the blossoms in the first stage
 * @param immature of the berries in the second stage
 * @param ripe     of the berries that can be picked
 */
public record Berry(Item item, int bush, int bloom, int immature, int ripe) {
    private static final String FOOD = "gregtech:gt.multiitem.food";
    private static final String BERRIES_OF_MATERIALS = "plantGtBerry";

    private record Colors(int bush, int bloom, int immature, int ripe) {}

    private static final Colors COTTON = new Colors(0x22CC22, 0x33CC33, 0x44CC44, 0xEEEEEE);

    /** Stage numbers as in the original, from nothing to ripe. */
    static final int RIPE = 3;

    /** Berries are registered elsewhere, so they are looked up when somebody asks. */
    private static final class Lookup {
        static final List<Berry> WILD = new ArrayList<>();
        static final Map<Item, Berry> BY_ITEM = new IdentityHashMap<>();

        static {
            add(Items.STRING, COTTON);
            addFood(110, 0x22FF22, 0xFFCCCC, 0x6666DD, 0x0000FF); // Blueberry
            addFood(130, 0x44FF44, 0xCCFFCC, 0xAAFFAA, 0xCCFFCC); // Candleberry
            addFood(140, 0x00DD00, 0xFFCCCC, 0x66FF66, 0xFF0000); // Cranberry
            addFood(150, 0x33FF33, 0xAAAAAA, 0x66FF66, 0x111111); // Black currants
            addFood(160, 0x33FF33, 0xAAAAAA, 0x66FF66, 0xEEEEDD); // White currants
            addFood(170, 0x33FF33, 0xAAAAAA, 0x66FF66, 0xEE0000); // Red currants
            addFood(180, 0x11FF11, 0xFFCCCC, 0x663333, 0x331111); // Blackberry
            addFood(190, 0x11FF11, 0xFFCCCC, 0x664444, 0xFFAAAA); // Raspberry
        }

        private static void addFood(int number, int bush, int bloom, int immature, int ripe) {
            OldItems.find(FOOD, number).forEach(item -> add(item, new Colors(bush, bloom, immature, ripe)));
        }

        private static void add(Item item, Colors colors) {
            Berry berry = of(item, colors);
            WILD.add(berry);
            BY_ITEM.put(item, berry);
        }
    }

    /** All that grow in nature. The noise of the world chooses from them, so their order must not change. */
    public static List<Berry> wild() {
        return Lookup.WILD;
    }

    /** As in the original, anything can grow on a bush, and what is unknown looks like cotton. */
    public static Berry of(Item item) {
        Berry known = Lookup.BY_ITEM.get(item);
        if (known != null) return known;
        return MaterialItemLookup.contentOf(new ItemStack(item)).filter(content -> content.form().name().equals(BERRIES_OF_MATERIALS))
                .map(content -> new Berry(item, 0x009000, 0xFF9090, 0x80FF80, content.material().colors().opaqueArgb(MatterState.SOLID) & 0xFFFFFF))
                .orElseGet(() -> of(item, COTTON));
    }

    private static Berry of(Item item, Colors colors) {
        return new Berry(item, colors.bush, colors.bloom, colors.immature, colors.ripe);
    }

    public int berryColor(int stage) {
        return switch (stage) {
            case 1 -> bloom;
            case 2 -> immature;
            default -> ripe;
        };
    }
}
