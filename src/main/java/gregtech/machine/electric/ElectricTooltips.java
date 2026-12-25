package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.electric.ElectricConverterBlock.Outlet;
import gregtech.machine.flux.FluxExchange;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.rotation.ConverterProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** What the original tells about everything electric but wires. */
final class ElectricTooltips {
    private static final int PERCENT = 100;

    private ElectricTooltips() {}

    static void addConverter(ElectricConverterBlock block, List<Component> lines) {
        ConverterProcess process = block.createProcess();
        addInput(block.input(), process.input(), block.kind().input(), lines);
        for (Outlet outlet : block.outlets()) addOutput(outlet.type(), process.output(), outlet.sides(), lines);
        if (block.kind() == ConverterKind.TRANSFORMER) lines.add(line("efficiency", ChatFormatting.YELLOW));
        else addEfficiency(block.input(), process.input().recommended(), block.outlets().getFirst().type(), process.output().recommended() * block.outlets().size(), lines);
        // These give something on both ends, but other machines can only take it on one side.
        if (block.outlets().size() > 1) lines.add(line("extenders", ChatFormatting.GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
        switch (block.kind()) {
            case MOTOR, FLUX_MOTOR, TRANSFORMER -> lines.add(line("direction", ChatFormatting.DARK_GRAY));
            case HEATER, FLUX_HEATER -> lines.add(line("contact", ChatFormatting.DARK_RED));
            default -> {}
        }
    }

    /** One unit of anything is worth four of flux. */
    private static void addEfficiency(EnergyType input, long taken, EnergyType output, long given, List<Component> lines) {
        double worth = (double) given * worthOf(input) / (taken * worthOf(output));
        lines.add(line("efficiency_of", ChatFormatting.YELLOW, String.format(Locale.ROOT, "%.2f", PERCENT * worth)));
    }

    private static long worthOf(EnergyType type) {
        return type == EnergyType.FLUX ? FluxExchange.FLUX_PER_UNIT : 1;
    }

    static void addEngine(EnergyType input, ElectricEngineProcess process, List<Component> lines) {
        addInput(input, process.input(), Sides.BACK, lines);
        addOutput(EnergyType.PISTON, PacketLimits.around(process.output()), Sides.FRONT, lines);
        // The original counts pushes and pulls.
        addEfficiency(input, process.input().recommended(), EnergyType.PISTON, 2 * process.output(), lines);
        lines.add(line("screwdriver", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addBatteryBox(BatteryBoxBlock box, List<Component> lines) {
        addInput(box.input(), box.createProcess().input(), Sides.ANY_BUT_FRONT, lines);
        addOutput(box.output(), new PacketLimits(box.voltage(), box.voltage(), box.voltage()), Sides.FRONT, lines);
        for (int number = 1; number <= 3; number++) lines.add(line("selector." + number, ChatFormatting.DARK_GRAY));
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addSolarPanel(long output, List<Component> lines) {
        addOutput(EnergyType.ELECTRICITY, new PacketLimits(output / 8, output, output), Sides.FRONT, lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
    }

    static void addLongDistanceTransformer(PacketLimits input, PacketLimits output, List<Component> lines) {
        addInput(EnergyType.ELECTRICITY, input, Sides.FRONT, lines);
        addOutput(EnergyType.ELECTRICITY, output, Sides.BACK, lines);
        lines.add(line("facing", ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.gregtech.hopper.soft_hammer").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
    }

    static void addPowerCell(PowerCellType type, long stored, List<Component> lines) {
        long capacity = type.cell().capacity();
        if (type.shape() == PowerCellType.Shape.ZPM && (stored <= 0 || stored >= capacity)) {
            lines.add(line("zpm.artifact", ChatFormatting.AQUA));
            lines.add(line("zpm.capacity", ChatFormatting.WHITE, String.valueOf(capacity), type.energyType().unit()));
        } else if (capacity > 0) {
            addCell(type.cell(), type.energyType(), stored, lines);
        }
    }

    static void addBattery(BatteryType type, long stored, List<Component> lines) {
        addCell(type.cell(), type.energyType(), stored, lines);
    }

    private static void addCell(BatteryCell cell, EnergyType type, long stored, List<Component> lines) {
        PacketLimits limits = cell.limits();
        boolean isWeak = limits.minimum() <= 1;
        lines.add(line(isWeak ? "battery.weak" : "battery", ChatFormatting.WHITE, number(stored), number(cell.capacity()),
                type.unit(), number(isWeak ? limits.maximum() : limits.recommended())));
    }

    private static void addInput(EnergyType type, PacketLimits limits, Sides sides, List<Component> lines) {
        lines.add(limits("input", ChatFormatting.GREEN, type, limits, sides));
        if (type == EnergyType.FLUX) lines.add(line("accepts_flux", ChatFormatting.GOLD));
    }

    private static void addOutput(EnergyType type, PacketLimits limits, Sides sides, List<Component> lines) {
        lines.add(limits("output", ChatFormatting.RED, type, limits, sides));
        if (type == EnergyType.FLUX) lines.add(line("emits_flux", ChatFormatting.GOLD));
        if (type == EnergyType.PISTON) lines.add(line("emits_flux.lossy", ChatFormatting.GOLD));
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
