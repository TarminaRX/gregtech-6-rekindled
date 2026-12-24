package gregtech.wire;

import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.ResourceNames;
import gregtech.wire.flow.WireLoad;
import net.minecraft.nbt.CompoundTag;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One size of wire or cable in one material, with the numbers of the exported data.
 *
 * @param form         such as {@code wireGt02} or {@code cableGt08}
 * @param insulated    whether it is a cable
 * @param voltage      the biggest packet it can stand, in EU
 * @param amperage     how many packets per tick it can stand
 * @param loss         what every packet loses in each block, in EU
 * @param hurtsOnTouch whether creatures get a shock from it
 * @param diameter     in sixteenths of a block
 * @param color        of the material, as RGB
 */
public record WireType(
        MachineDefinition definition, MaterialForm form, Material material, boolean insulated, long voltage, long amperage,
        long loss, boolean hurtsOnTouch, int diameter, float hardness, float resistance, int color) {
    private static final int SIXTEENTHS = 16;
    /** The name is the only place that says how many wires are bundled, such as {@code 12x Tin Cable}. */
    private static final Pattern NAME = Pattern.compile("(\\d+)x .* (Wire|Cable)");

    public static WireType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        boolean insulated = switch (parameters.getInt("gt.piperender")) {
            case 0 -> false;
            case 1 -> true;
            default -> throw new IllegalStateException(definition.displayName() + " looks like nothing that is known");
        };
        return new WireType(
                definition,
                formOf(definition, insulated),
                MaterialCatalog.get().material(parameters.getString("gt.material")),
                insulated,
                parameters.getLong("gt.pipesize"),
                parameters.getLong("gt.pipebandwidth"),
                parameters.getLong("gt.pipeloss"),
                parameters.getBoolean("gt.contactdamage"),
                Math.round(parameters.getFloat("gt.diameter") * SIXTEENTHS),
                parameters.getFloat("gt.hardness"),
                parameters.getFloat("gt.resistance"),
                parameters.getInt("gt.color"));
    }

    private static MaterialForm formOf(MachineDefinition definition, boolean insulated) {
        Matcher name = NAME.matcher(definition.displayName());
        if (!name.matches() || name.group(2).equals("Cable") != insulated) {
            throw new IllegalStateException("Is this a wire or a cable? " + definition.displayName());
        }
        return MaterialCatalog.get().form((insulated ? "cableGt%02d" : "wireGt%02d").formatted(Integer.parseInt(name.group(1))));
    }

    /** Its identifier, such as {@code wire_gt02/copper}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return ResourceNames.itemPath(form, material);
    }

    WireLoad createLoad() {
        return new WireLoad(voltage, amperage, loss);
    }
}
