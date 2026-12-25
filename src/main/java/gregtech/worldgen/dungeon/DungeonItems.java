package gregtech.worldgen.dungeon;

import java.util.Map;

/** Items of the original that its dungeons contain, by their old names and damage values, as the export found them. */
final class DungeonItems {
    static final String BOOKS = "gregtech:gt.multiitem.books", SMALL_THINGS = "gregtech:gt.multiitem.randomtools",
            BOTTLES = "gregtech:gt.multiitem.bottles", TOOLS = "gregtech:gt.metatool.01";
    static final int MATCHBOX_FULL = 5003, LIGHTER_FULL = 5006, LIGHTER_EMPTY = 5004, DUCT_TAPE = 12002;
    /** A hard hammer of vanadium steel on a handle of spruce. */
    static final int HARD_HAMMER = 12;

    private static final Map<String, Integer> BOTTLE_DAMAGE = Map.of("Bottle_Mercury", 32765, "Bottle_Glue", 32766, "Bottle_Lubricant", 32764,
            "Bottle_Ink", 32000, "Bottle_Purple_Drink", 1600, "Bottle_Holy_Water", 1700, "Bottle_Indigo", 32001);
    /** What a glass bottle becomes when it is filled with a drink. */
    private static final Map<String, Integer> FILLED = Map.of(OldFluids.PURPLE_DRINK, 1600, OldFluids.VODKA, 301, OldFluids.MEAD, 1305,
            OldFluids.WHISKEY, 602, OldFluids.WINE, 112);

    private DungeonItems() {}

    static OldStack bottle(String name, int count) {
        if (name.equals("Bottle_Empty")) return OldStack.of("minecraft:glass_bottle", 0, count);
        return OldStack.of(BOTTLES, BOTTLE_DAMAGE.get(name), count);
    }

    static OldStack filledBottle(String fluid) {
        return OldStack.of(BOTTLES, FILLED.get(fluid), 1);
    }
}
