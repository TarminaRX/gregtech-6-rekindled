package gregtech.food;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What tooltips say about everything that one can eat or drink. */
public final class FoodTooltips {
    private FoodTooltips() {}

    public static void add(FoodStat food, List<Component> lines) {
        if (food.hunger() > 0 || food.saturation() > 0) add(food.hunger(), food.saturation(), lines);
        if (food.explodes()) lines.add(Component.translatable("tooltip.gregtech.food.explosive").withStyle(ChatFormatting.DARK_RED));
        if (food.isRotten()) lines.add(Component.translatable("tooltip.gregtech.food.rotten").withStyle(ChatFormatting.DARK_RED));
    }

    public static void add(int hunger, float saturation, List<Component> lines) {
        lines.add(Component.translatable("tooltip.gregtech.food", hunger, String.valueOf(saturation)).withStyle(ChatFormatting.RED));
    }
}
