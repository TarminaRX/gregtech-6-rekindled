package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.electric.ElectricConverterBlock.Outlet;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.ConverterProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What the original tells about everything electric but wires. */
final class ElectricTooltips {
    private ElectricTooltips() {}

    static void addConverter(ElectricConverterBlock block, List<Component> lines) {
        ConverterProcess process = block.createProcess();
        addInput(block.input(), process.input(), block.kind().input(), lines);
        for (Outlet outlet : block.outlets()) addOutput(outlet.type(), process.output(), outlet.sides(), lines);
        if (block.kind() == ConverterKind.TRANSFORMER) lines.add(line("efficiency", ChatFormatting.YELLOW));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
        switch (block.kind()) {
            case MOTOR, TRANSFORMER -> lines.add(line("direction", ChatFormatting.DARK_GRAY));
            case HEATER -> lines.add(line("contact", ChatFormatting.DARK_RED));
            default -> {}
        }
    }

    static void addEngine(ElectricEngineProcess process, List<Component> lines) {
        addInput(EnergyType.ELECTRICITY, process.input(), Sides.BACK, lines);
        addOutput(EnergyType.PISTON, PacketLimits.around(process.output()), Sides.FRONT, lines);
        lines.add(line("screwdriver", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addBatteryBox(long voltage, BatteryBoxProcess process, List<Component> lines) {
        addInput(EnergyType.ELECTRICITY, process.input(), Sides.ANY_BUT_FRONT, lines);
        addOutput(EnergyType.ELECTRICITY, new PacketLimits(voltage, voltage, voltage), Sides.FRONT, lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addSolarPanel(long output, List<Component> lines) {
        addOutput(EnergyType.ELECTRICITY, new PacketLimits(output / 8, output, output), Sides.FRONT, lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addBattery(BatteryType type, long stored, List<Component> lines) {
        PacketLimits limits = type.cell().limits();
        boolean isWeak = limits.minimum() <= 1;
        lines.add(line(isWeak ? "battery.weak" : "battery", ChatFormatting.WHITE, number(stored), number(type.cell().capacity()),
                type.energyType().unit(), number(isWeak ? limits.maximum() : limits.recommended())));
    }

    private static void addInput(EnergyType type, PacketLimits limits, Sides sides, List<Component> lines) {
        lines.add(limits("input", ChatFormatting.GREEN, type, limits, sides));
    }

    private static void addOutput(EnergyType type, PacketLimits limits, Sides sides, List<Component> lines) {
        lines.add(limits("output", ChatFormatting.RED, type, limits, sides));
    }

    private static Component limits(String key, ChatFormatting color, EnergyType type, PacketLimits limits, Sides sides) {
        String unit = type.unit();
        String recommended = number(limits.recommended());
        if (limits.minimum() == limits.maximum()) return line(key + ".exact", color, recommended, unit);
        Component where = Component.translatable(sides.translationKey());
        if (limits.minimum() <= 1) return line(key + ".up_to", color, recommended, unit, number(limits.maximum()), where);
        return line(key, color, recommended, unit, number(limits.minimum()), number(limits.maximum()), where);
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.electric." + key, values).withStyle(color);
    }

    static String number(long number) {
        return String.format("%,d", number);
    }
}
