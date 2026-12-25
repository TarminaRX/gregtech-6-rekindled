package gregtech.machine.fuel;

import gregtech.energy.EnergyType;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.machine.electric.Sides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What the original tells about everything that burns fluids or takes their heat, and about automatic tools. */
public final class FuelTooltips {
    /** How far a fire can be away. */
    private static final int FIRE_METRES = 3;

    private FuelTooltips() {}

    /** @param isBed whether it burns dust in molten calcite */
    public static void addBurningBox(BurningBoxBlock box, String fuels, boolean isBed, List<Component> lines) {
        addOutput(fuels, box.efficiency(), box.rate(), EnergyType.HEAT, lines);
        lines.add(line("air", ChatFormatting.GOLD));
        if (isBed) lines.add(line("ashes", ChatFormatting.GOLD));
        lines.add(line("ignite", ChatFormatting.GOLD));
        if (isBed) lines.add(line("calcite", ChatFormatting.GOLD));
        lines.add(line("click", ChatFormatting.GOLD));
        addDangers(lines);
        if (!isBed) lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addConverter(FuelConverterProcess<?> process, Fuels fuels, EnergyType type, List<Component> lines) {
        addOutput(fuels.map().displayName(), process.efficiency(), process.rate(), type, lines);
        lines.add(Component.translatable("tooltip.gregtech.tank.funnel_and_tap").withStyle(ChatFormatting.GOLD));
        if (type == EnergyType.HEAT) addDangers(lines);
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    /** @param kind what it does, "hammer" or "igniter" */
    public static void addAutomaticTool(String kind, int quality, EnergyType type, long minimum, long input, Sides sides, List<Component> lines) {
        lines.add(line(kind, ChatFormatting.AQUA));
        lines.add(line("quality", ChatFormatting.AQUA, quality));
        Component where = Component.translatable(sides == Sides.BACK ? "tooltip.gregtech.sides.back" : "tooltip.gregtech.sides.any_but_front");
        lines.add((minimum <= 1
                ? Component.translatable("tooltip.gregtech.electric.input.up_to", number(input), type.unit(), number(input * 2), where)
                : Component.translatable("tooltip.gregtech.electric.input", number(input), type.unit(), number(minimum), number(input * 2), where))
                .withStyle(ChatFormatting.GREEN));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    private static void addOutput(String fuels, int efficiency, long rate, EnergyType type, List<Component> lines) {
        lines.add(line("recipes", ChatFormatting.AQUA, fuels));
        lines.add(line("efficiency", ChatFormatting.YELLOW, String.format("%d.%02d", efficiency / 100, efficiency % 100)));
        lines.add(Component.translatable("tooltip.gregtech.electric.output.exact", number(rate), type.unit()).withStyle(ChatFormatting.RED));
    }

    private static void addDangers(List<Component> lines) {
        lines.add(line("fire", ChatFormatting.DARK_RED, FIRE_METRES));
        lines.add(line("contact", ChatFormatting.DARK_RED));
    }

    private static String number(long number) {
        return String.format("%,d", number);
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.fuel." + key, values).withStyle(color);
    }
}
