package gregtech.machine.basic;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Where the slots of a machine are on its screen. The inputs are left of the progress bar and the outputs right of it.
 *
 * <p>The backgrounds of all screens have three columns and four rows on each side. The bottom row and then the one above
 * belong to the tanks.
 */
public final class SlotLayout {
    public record Position(int x, int y) {}

    private static final int COLUMNS = 3;
    private static final int SLOT_SIZE = 18;
    private static final int INPUT_X = 17;
    private static final int OUTPUT_X = 107;
    private static final int TOP_ROW = 7;
    private static final int MIDDLE_ROW = 25;
    private static final int TANK_ROW = 63;
    private static final int HALF_ROW = 9;

    private SlotLayout() {}

    static List<Position> inputs(int slots, int tanks) {
        return IntStream.range(0, slots).mapToObj(slot -> {
            // Rows that are not full stay close to the progress bar, except the third.
            boolean isShortThirdRow = slot >= 2 * COLUMNS && slots <= 3 * COLUMNS;
            int gap = isShortThirdRow ? 0 : columns(slots) - rowLength(slot, slots);
            int shift = isShortThirdRow ? 0 : COLUMNS - columns(slots) + gap;
            return position(INPUT_X + shift * SLOT_SIZE, slot, slots, tanks);
        }).toList();
    }

    static List<Position> outputs(int slots, int tanks) {
        return IntStream.range(0, slots).mapToObj(slot -> {
            // The original moves the last row to the right if it is the fourth.
            int gap = slot >= 3 * COLUMNS ? COLUMNS - rowLength(slot, slots) : 0;
            return position(OUTPUT_X + gap * SLOT_SIZE, slot, slots, tanks);
        }).toList();
    }

    static List<Position> inputTanks(int tanks) {
        return IntStream.range(0, tanks).mapToObj(tank -> new Position(
                INPUT_X + (COLUMNS - 1 - tank % COLUMNS) * SLOT_SIZE, TANK_ROW - tank / COLUMNS * SLOT_SIZE)).toList();
    }

    static List<Position> outputTanks(int tanks) {
        return IntStream.range(0, tanks).mapToObj(tank -> new Position(
                OUTPUT_X + tank % COLUMNS * SLOT_SIZE, TANK_ROW - tank / COLUMNS * SLOT_SIZE)).toList();
    }

    private static Position position(int left, int slot, int slots, int tanks) {
        int columns = columns(slots);
        return new Position(left + slot % columns * SLOT_SIZE, firstRow(slots, tanks) + slot / columns * SLOT_SIZE);
    }

    /** Four slots form a square. */
    private static int columns(int slots) {
        return slots == 4 ? 2 : Math.min(slots, COLUMNS);
    }

    private static int rowLength(int slot, int slots) {
        int columns = columns(slots);
        return Math.min(columns, slots - slot / columns * columns);
    }

    /** Slots are centred on the progress bar, unless they need the room or tanks do. */
    private static int firstRow(int slots, int tanks) {
        if (slots <= COLUMNS) return tanks > 2 * COLUMNS ? TOP_ROW : MIDDLE_ROW;
        if (slots <= 2 * COLUMNS) return tanks > COLUMNS ? TOP_ROW : MIDDLE_ROW - HALF_ROW;
        return TOP_ROW;
    }
}
