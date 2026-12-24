package gregtech.pipe;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ResourceNames;
import net.minecraft.nbt.CompoundTag;

import java.util.Locale;

/**
 * One size of fluid pipe in one material, with the numbers of the exported data.
 *
 * @param capacity       how much each of its tanks holds, in thousandths of a bucket. It passes on half of that per tick
 * @param maxTemperature in Kelvin; anything hotter sets it on fire
 * @param hurtsOnTouch   whether hot or cold contents can be felt from outside
 * @param rigid          false for rubber, which is softer than the others
 * @param flammability   on the scale of vanilla, where planks have 20
 * @param color          of the material, as RGB
 */
public record FluidPipeType(
        MachineDefinition definition, PipeSize size, Material material, long capacity, long maxTemperature,
        boolean gasProof, boolean acidProof, boolean plasmaProof, boolean magicProof,
        boolean hurtsOnTouch, boolean rigid, int flammability, float hardness, float resistance, int color) {
    private static final int SIXTEENTHS = 16;

    public static FluidPipeType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        return new FluidPipeType(
                definition,
                PipeSize.of(Math.round(parameters.getFloat("gt.diameter") * SIXTEENTHS), parameters.getInt("gt.tankcount")),
                MaterialCatalog.get().material(parameters.getString("gt.material")),
                parameters.getLong("gt.tankcap"),
                parameters.getLong("gt.temperature"),
                parameters.getBoolean("gt.gasproof"),
                parameters.getBoolean("gt.acidproof"),
                parameters.getBoolean("gt.plasmaproof"),
                parameters.getBoolean("gt.magicproof"),
                parameters.getBoolean("gt.contactdamage"),
                parameters.getBoolean("gt.opaque"),
                parameters.getInt("gt.flammability"),
                parameters.getFloat("gt.hardness"),
                parameters.getFloat("gt.resistance"),
                parameters.getInt("gt.color"));
    }

    /** Its identifier, such as {@code fluid_pipe/medium/bronze}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return "fluid_pipe/" + size.name().toLowerCase(Locale.ROOT) + "/" + ResourceNames.toSnakeCase(material.name());
    }
}
