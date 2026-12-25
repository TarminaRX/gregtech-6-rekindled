package gregtech.wire.redstone;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.ResourceNames;
import net.minecraft.nbt.CompoundTag;

/**
 * A wire for redstone in one material, bare or insulated, with the numbers of the exported data.
 *
 * @param loss     what a signal loses in each block, in parts of {@link RedstoneWireBlockEntity#FULL_STEP}
 * @param diameter in sixteenths of a block
 * @param color    of the material, as RGB
 */
public record RedstoneWireType(
        MachineDefinition definition, Material material, boolean insulated, long loss, int diameter, float hardness,
        float resistance, int color) {
    private static final int SIXTEENTHS = 16;
    private static final String INSULATED_CLASS = "Insulated";

    public static RedstoneWireType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        return new RedstoneWireType(
                definition,
                MaterialCatalog.get().material(parameters.getString("gt.material")),
                definition.originalClass().endsWith(INSULATED_CLASS),
                Math.max(1, parameters.getLong("gt.pipeloss")),
                Math.round(parameters.getFloat("gt.diameter") * SIXTEENTHS),
                parameters.getFloat("gt.hardness"),
                parameters.getFloat("gt.resistance"),
                parameters.getInt("gt.color"));
    }

    public MaterialForm form() {
        return MaterialCatalog.get().form(insulated ? "cableGt01" : "wireGt01");
    }

    /** How many blocks it takes until a signal is weaker by one. */
    public long range() {
        return RedstoneWireBlockEntity.FULL_STEP / loss;
    }

    /** Whether it gives light. Under insulation nobody would see it. */
    public boolean glows() {
        return !insulated && material.hasTag(MaterialTags.GLOWING);
    }

    /** Its identifier, such as {@code redstone_wire/red_alloy}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return "redstone_wire/" + ResourceNames.toSnakeCase(material.name()) + (insulated ? "/insulated" : "");
    }
}
