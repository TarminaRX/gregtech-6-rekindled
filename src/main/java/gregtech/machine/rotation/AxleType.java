package gregtech.machine.rotation;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import net.minecraft.nbt.CompoundTag;

import java.util.Locale;

/**
 * One size of axle in one material, with the numbers of the exported data.
 *
 * @param maximumSpeed in RU per packet, in either direction
 * @param maximumPower how many packets can go through it per tick
 * @param flammability on the scale of vanilla, where planks have 20
 * @param color        of the material, as RGB
 */
public record AxleType(
        MachineDefinition definition, AxleSize size, Material material, long maximumSpeed, long maximumPower,
        int flammability, int color) {
    private static final int SIXTEENTHS = 16;

    public static AxleType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        return new AxleType(definition, AxleSize.of(Math.round(parameters.getFloat("gt.diameter") * SIXTEENTHS)),
                MaterialCatalog.get().material(parameters.getString("gt.material")),
                parameters.getLong("gt.pipesize"), parameters.getLong("gt.pipebandwidth"),
                parameters.getInt("gt.flammability"), parameters.getInt("gt.color"));
    }

    /** Its identifier, such as {@code axle/small/bronze}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return "axle/" + size.name().toLowerCase(Locale.ROOT) + "/" + ResourceNames.toSnakeCase(material.name());
    }
}
