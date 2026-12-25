package gregtech.recipe.viewer;

import gregtech.recipe.RecipeMapSettings;

import java.util.ArrayList;
import java.util.List;

/**
 * Where NEI put the slots of a recipe map, from {@code NEI_RecipeMap.CachedDefaultRecipe}. Positions are those of the
 * machine's own screen, where the item sits inside the slot.
 */
public final class NeiLayout {
    private static final int[] INPUT_COLUMNS = {17, 35, 53};
    private static final int[] OUTPUT_COLUMNS = {107, 125, 143};
    private static final int[] ROWS = {7, 25, 43, 61};
    /** Where the machines go that do the recipes. */
    public static final Position CATALYST = new Position(152, 83);
    private static final int FLUID_INPUT_X = 53;
    private static final int FLUID_OUTPUT_X = 107;
    private static final int FLUID_Y = 63;
    private static final int STEP = 18;
    private static final int TANKS_PER_ROW = 3;

    public record Position(int x, int y) {}

    private NeiLayout() {}

    public static List<Position> itemInputs(RecipeMapSettings map) {
        return items(INPUT_COLUMNS, map.inputSlots(), map.fluidInputSlots(), true);
    }

    public static List<Position> itemOutputs(RecipeMapSettings map) {
        return items(OUTPUT_COLUMNS, map.outputSlots(), map.fluidOutputSlots(), false);
    }

    /** Tanks fill from right to left and from the bottom up, next to the slots. */
    public static List<Position> fluidInputs(RecipeMapSettings map) {
        List<Position> positions = new ArrayList<>();
        for (int i = 0; i < map.fluidInputSlots(); i++) positions.add(new Position(FLUID_INPUT_X - i % TANKS_PER_ROW * STEP, FLUID_Y - i / TANKS_PER_ROW * STEP));
        return positions;
    }

    public static List<Position> fluidOutputs(RecipeMapSettings map) {
        List<Position> positions = new ArrayList<>();
        for (int i = 0; i < map.fluidOutputSlots(); i++) positions.add(new Position(FLUID_OUTPUT_X + i % TANKS_PER_ROW * STEP, FLUID_Y - i / TANKS_PER_ROW * STEP));
        return positions;
    }

    /**
     * Up to three slots sit in one row, which moves up if there are more than six tanks. Up to six sit in two rows, which
     * move up if there are more than three. From seven on the grid starts at the top and fills a fourth row at its end.
     */
    private static List<Position> items(int[] columns, int count, int tanks, boolean isInput) {
        List<Position> positions = new ArrayList<>();
        if (count <= 3) {
            int y = tanks > 6 ? ROWS[0] : ROWS[1];
            int first = isInput ? 3 - count : 0;
            for (int i = 0; i < count; i++) positions.add(new Position(columns[first + i], y));
            return positions;
        }
        if (count <= 6) {
            int top = tanks > 3 ? 7 : 16;
            int bottom = tanks > 3 ? 25 : 34;
            int perRow = count == 4 ? 2 : 3;
            int firstTop = isInput ? 3 - perRow : 0;
            for (int i = 0; i < perRow; i++) positions.add(new Position(columns[firstTop + i], top));
            int below = count - perRow;
            int firstBottom = isInput ? 3 - below : 0;
            for (int i = 0; i < below; i++) positions.add(new Position(columns[firstBottom + i], bottom));
            return positions;
        }
        int inGrid = Math.min(count, 9);
        for (int i = 0; i < inGrid; i++) positions.add(new Position(columns[i % 3], ROWS[i / 3]));
        int last = Math.min(count, 12) - 9;
        // The fourth row ends at the right, on both sides of the arrow.
        for (int i = 0; i < last; i++) positions.add(new Position(columns[3 - last + i], ROWS[3]));
        return positions;
    }
}
