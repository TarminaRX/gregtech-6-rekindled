package gregtech.machine.multiblock.power;

import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.steam.BoilerProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What the original tells about large machines that make power. LargePowerAssets has the texts. */
final class PowerTooltips {
    private PowerTooltips() {}

    static void addBoiler(BoilerProcess boiler, long output, List<Component> lines) {
        lines.add(line("boiler.converts", ChatFormatting.AQUA, BoilerProcess.STEAM_PER_WATER, BoilerProcess.HEAT_PER_WATER));
        addEfficiency(boiler.efficiency(), lines);
        lines.add(line("boiler.input", ChatFormatting.GREEN, boiler.recommendedHeat()));
        lines.add(line("boiler.heat_capacity", ChatFormatting.GREEN, boiler.capacity()));
        lines.add(line("boiler.output", ChatFormatting.RED, output));
        lines.add(line("boiler.steam_capacity", ChatFormatting.RED, boiler.capacity()));
        lines.add(line("boiler.water", ChatFormatting.GOLD));
        lines.add(line("boiler.pressure", ChatFormatting.DARK_RED));
        lines.add(line("boiler.heat", ChatFormatting.DARK_RED));
        lines.add(line("boiler.chisel", ChatFormatting.DARK_GRAY));
        addFacing(lines);
    }

    static void addInput(PacketLimits limits, String unit, List<Component> lines) {
        lines.add(MultiblockTooltips.line("input", ChatFormatting.GREEN, limits.recommended(), unit, limits.minimum(), limits.maximum()));
    }

    static void addOutput(PacketLimits limits, String unit, List<Component> lines) {
        lines.add(line("output", ChatFormatting.RED, limits.recommended(), unit, limits.minimum(), limits.maximum()));
    }

    static void addExhaust(List<Component> lines) {
        lines.add(line("exhaust", ChatFormatting.GOLD));
    }

    static void addHeatExchanger(long output, List<Component> lines) {
        lines.add(MultiblockTooltips.line("recipes", ChatFormatting.AQUA, line("hot_fuels", ChatFormatting.WHITE)));
        addEfficiency(BoilerProcess.FULL_EFFICIENCY, lines);
        lines.add(line("output.exact", ChatFormatting.RED, output, "HU"));
        lines.add(line("funnel_and_tap", ChatFormatting.GOLD));
        addFacing(lines);
    }

    /** @param efficiency in 1/10000 */
    static void addEfficiency(long efficiency, List<Component> lines) {
        lines.add(MultiblockTooltips.line("efficiency", ChatFormatting.YELLOW, "%d.%02d".formatted(efficiency / 100, efficiency % 100)));
    }

    static void addFacing(List<Component> lines) {
        lines.add(MultiblockTooltips.line("facing", ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return MultiblockTooltips.line("power." + key, color, values);
    }
}
