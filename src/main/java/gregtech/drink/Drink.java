package gregtech.drink;

import gregtech.food.FoodStat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.UseAnim;

import java.util.List;

/**
 * What one gulp of a fluid does.
 *
 * @param fluid   its name in the original
 * @param comment what the tooltip says about it. May be empty, and may have the original's codes for colours in it
 */
public record Drink(String fluid, String comment, FoodStat stat) {
    /** How much of a fluid is one gulp, in thousandths of a bucket. */
    public static final int AMOUNT = 250;
    private static final int TICKS_PER_HUNGER = 8;

    /** @param shortest the original takes 16 ticks for a bottle, and 32 for everything else */
    int ticks(int shortest) {
        return Math.max(stat.hunger() * TICKS_PER_HUNGER, shortest);
    }

    /** A few are thick enough to be eaten. */
    UseAnim animation() {
        return stat.isDrink() ? UseAnim.DRINK : UseAnim.EAT;
    }

    public void describe(List<Component> lines) {
        if (!comment.isEmpty()) lines.add(Component.translatable("tooltip.gregtech.drink." + fluid));
        if (stat.hunger() > 0 || stat.saturation() > 0) {
            lines.add(Component.translatable("tooltip.gregtech.drink.food", stat.hunger(), stat.saturation()).withStyle(ChatFormatting.RED));
        }
        if (stat.explodes()) lines.add(Component.translatable("tooltip.gregtech.drink.explosive").withStyle(ChatFormatting.DARK_RED));
        if (stat.isRotten()) lines.add(Component.translatable("tooltip.gregtech.drink.rotten").withStyle(ChatFormatting.DARK_RED));
    }
}
