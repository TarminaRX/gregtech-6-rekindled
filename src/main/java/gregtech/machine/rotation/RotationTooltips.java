package gregtech.machine.rotation;

import gregtech.machine.processing.PacketLimits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What the original tells about everything that turns. */
final class RotationTooltips {
    private RotationTooltips() {}

    static void addAxle(AxleType type, List<Component> lines) {
        lines.add(line("speed", ChatFormatting.AQUA, number(type.maximumSpeed())));
        lines.add(line("power", ChatFormatting.AQUA, number(type.maximumPower())));
        lines.add(line("connections", ChatFormatting.DARK_GRAY));
    }

    static void addGearbox(long maximumSpeed, GearSet parts, List<Component> lines) {
        if (!parts.fits()) lines.add(line("gearbox.wrong", ChatFormatting.RED));
        lines.add(line("speed", ChatFormatting.AQUA, number(maximumSpeed)));
        lines.add(line("gearbox.gears", ChatFormatting.DARK_GRAY));
        lines.add(line("gearbox.axle", ChatFormatting.DARK_GRAY));
        lines.add(line("gearbox.soft_hammer", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
    }

    static void addTurbine(SteamTurbineProcess turbine, List<Component> lines) {
        addLimits("turbine.input", ChatFormatting.GREEN, turbine.input(), lines);
        addLimits("turbine.output", ChatFormatting.RED, turbine.output(), lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
        lines.add(line("direction", ChatFormatting.DARK_GRAY));
        lines.add(line("turbine.exhaust", ChatFormatting.GOLD));
    }

    static void addTransformer(ConverterProcess transformer, List<Component> lines) {
        addLimits("transformer.input", ChatFormatting.GREEN, transformer.input(), lines);
        addLimits("transformer.output", ChatFormatting.RED, transformer.output(), lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
        lines.add(line("direction", ChatFormatting.DARK_GRAY));
    }

    static void addEngine(ConverterProcess engine, List<Component> lines) {
        addLimits("engine.input", ChatFormatting.GREEN, engine.input(), lines);
        addLimits("engine.output", ChatFormatting.RED, engine.output(), lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    private static void addLimits(String key, ChatFormatting color, PacketLimits limits, List<Component> lines) {
        lines.add(line(key, color, number(limits.recommended()), number(limits.minimum()), number(limits.maximum())));
    }

    static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.rotation." + key, values).withStyle(color);
    }

    private static String number(long number) {
        return String.format("%,d", number);
    }
}
