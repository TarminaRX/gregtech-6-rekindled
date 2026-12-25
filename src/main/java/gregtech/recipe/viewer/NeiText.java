package gregtech.recipe.viewer;

import gregtech.recipe.MachineRecipe;

import java.util.ArrayList;
import java.util.List;

/** The lines that NEI wrote below the screen of a recipe, word for word, from {@code NEI_RecipeMap.drawExtras}. */
public final class NeiText {
    /** NEI's numbers start this far from the top of the screen, as it draws the screen from its fourth row. */
    public static final int FIRST_LINE_Y = 73;
    public static final int LINE_HEIGHT = 10;
    public static final int X = 10;
    private static final long TICKS_PER_SECOND = 20;
    private static final long TICKS_PER_MINUTE = 1200;
    private static final long TICKS_PER_HALF_HOUR = 36_000;
    private static final long SMALL_NUMBER = 10_000;

    /** @param row counts lines from {@link #FIRST_LINE_Y}; some are left out without moving the others */
    public record Line(int row, String text) {}

    private NeiText() {}

    public static List<Line> of(ShownRecipe shown) {
        NeiLook look = shown.map().look();
        MachineRecipe recipe = shown.recipe();
        long perTick = recipe.energyPerTick();
        long duration = recipe.duration();
        List<Line> lines = new ArrayList<>();
        if (perTick == 0) {
            if (look.showsVoltage()) lines.add(new Line(2, "Tier: unspecified"));
        } else {
            boolean gives = perTick < 0;
            long amount = Math.abs(perTick);
            lines.add(new Line(0, (gives ? "Gain: " : "Costs: ") + number(amount * duration) + " GU"));
            String usage = (gives ? "Output: " : "Usage: ") + number(amount) + " GU/t";
            if (look.showsVoltage()) {
                if (!look.combinesPower()) lines.add(new Line(1, usage));
                lines.add(new Line(2, "Tier: " + number(look.power() == 0 ? 0 : amount / look.power()) + " GU"));
                lines.add(new Line(3, "Power: " + number(look.power())));
            } else if (amount != 1 && !look.combinesPower()) {
                lines.add(new Line(1, usage));
            }
        }
        if (duration > 0) lines.add(new Line(4, "Time: " + time(duration)));
        if (look.hasSpecialValue()) lines.add(new Line(5, look.specialPrefix() + number(shown.special()) + look.specialSuffix()));
        return lines;
    }

    private static String time(long ticks) {
        if (ticks < TICKS_PER_MINUTE) return number(ticks) + " ticks";
        if (ticks < TICKS_PER_HALF_HOUR) return number(ticks / TICKS_PER_SECOND) + " secs";
        return number(ticks / TICKS_PER_MINUTE) + " mins";
    }

    /** As the original wrote numbers: from 10000 on with a line between each three digits, such as 12_345. */
    public static String number(long value) {
        if (value > -SMALL_NUMBER && value < SMALL_NUMBER) return Long.toString(value);
        String digits = Long.toString(Math.abs(value));
        StringBuilder text = new StringBuilder(value < 0 ? "-" : "");
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) text.append('_');
            text.append(digits.charAt(i));
        }
        return text.toString();
    }
}
