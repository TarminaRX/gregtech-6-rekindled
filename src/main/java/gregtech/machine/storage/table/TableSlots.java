package gregtech.machine.storage.table;

import java.util.stream.IntStream;

/** Which slot of a crafting table is for what. The numbers are those of the original. */
final class TableSlots {
    /** The 16 on the table and the 36 below it. */
    static final int LAST_ON_TOP = 15;
    static final int FIRST_TOOL = 16;
    static final int LAST_TOOL = 20;
    static final int FIRST_OF_GRID = 21;
    static final int GRID_SIZE = 9;
    /** For a blueprint or a selector tag. */
    static final int PLAN = 30;
    /** What a player puts here, pipes take away. */
    static final int OUTBOX = 33;
    /** Nothing ever touches this one. */
    static final int PARKED = 34;
    static final int FIRST_BELOW = 35;
    static final int LAST_BELOW = 70;
    static final int COUNT = 71;

    static final int[] TOOLS = IntStream.rangeClosed(FIRST_TOOL, LAST_TOOL).toArray();
    static final int[] GRID = IntStream.range(FIRST_OF_GRID, FIRST_OF_GRID + GRID_SIZE).toArray();
    /** Where the grid is emptied into. */
    static final int[] STORAGE = IntStream.concat(IntStream.rangeClosed(0, LAST_ON_TOP), IntStream.rangeClosed(FIRST_BELOW, LAST_BELOW)).toArray();
    /** Where empty buckets and the like go. */
    static final int[] LEFTOVERS = IntStream.concat(IntStream.rangeClosed(0, LAST_TOOL), IntStream.rangeClosed(FIRST_BELOW, LAST_BELOW)).toArray();
    /** Where ingredients are taken from, starting with the last. */
    static final int[] SUPPLIES = IntStream.range(0, LEFTOVERS.length).map(i -> LEFTOVERS[LEFTOVERS.length - 1 - i]).toArray();

    private TableSlots() {}

    static boolean isOnTop(int slot) {
        return slot <= LAST_ON_TOP;
    }

    static boolean isBelow(int slot) {
        return slot >= FIRST_BELOW;
    }

    static boolean isInGrid(int slot) {
        return slot >= FIRST_OF_GRID && slot < FIRST_OF_GRID + GRID_SIZE;
    }
}
