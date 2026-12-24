package gregtech.machine.basic;

import gregtech.energy.EnergyType;
import gregtech.machine.processing.PacketLimits;
import gregtech.machine.processing.ProcessSettings;
import net.minecraft.nbt.CompoundTag;

/** Reads the settings of a basic machine from the exported data. Everything the data leaves out has a default. */
final class MachineParameters {
    private static final long DEFAULT_INPUT = 32;
    private static final int FULL_EFFICIENCY = 10_000;

    private MachineParameters() {}

    static ProcessSettings processSettings(CompoundTag parameters) {
        return new ProcessSettings(
                energyType(parameters.getString("gt.energy.accepted")),
                packetLimits(parameters),
                parameters.contains("gt.eff") ? Math.clamp(parameters.getInt("gt.eff"), 0, FULL_EFFICIENCY) : FULL_EFFICIENCY,
                parameters.getBoolean("gt.cheap.overclocking"),
                parameters.getBoolean("gt.no.constant.power"),
                Math.max(1, parameters.getInt("gt.parallel")),
                parameters.getBoolean("gt.paradura"));
    }

    private static PacketLimits packetLimits(CompoundTag parameters) {
        PacketLimits usual = PacketLimits.around(getLong(parameters, "gt.input", DEFAULT_INPUT));
        return new PacketLimits(
                getLong(parameters, "gt.input.min", usual.minimum()),
                usual.recommended(),
                getLong(parameters, "gt.input.max", usual.maximum()));
    }

    private static long getLong(CompoundTag parameters, String key, long fallback) {
        return parameters.contains(key) ? parameters.getLong(key) : fallback;
    }

    private static EnergyType energyType(String originalName) {
        return switch (originalName) {
            case "ENERGY.HEAT" -> EnergyType.HEAT;
            case "ENERGY.ELECTRICITY" -> EnergyType.ELECTRICITY;
            case "ENERGY.KINETIC_ROTATION" -> EnergyType.ROTATION;
            case "ENERGY.KINETIC_PUSH" -> EnergyType.PISTON;
            default -> throw new IllegalArgumentException("Unsupported energy type: " + originalName);
        };
    }
}
