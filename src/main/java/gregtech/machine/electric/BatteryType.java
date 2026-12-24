package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import net.minecraft.nbt.CompoundTag;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One kind of battery or energium crystal, with the numbers of the exported data.
 *
 * @param chemistry what it is made of, such as {@code lead_acid}
 * @param tier      such as {@code lv} or {@code t1}
 * @param look      its shape and its pictures
 * @param material  what a crystal consists of, or an empty string
 * @param color     of the bar that shows how full it is, or of the whole crystal
 */
public record BatteryType(
        MachineDefinition definition, String chemistry, String tier, BatteryLook look, EnergyType energyType,
        BatteryCell cell, String material, float hardness, float resistance, int color) {
    private static final Pattern NAME = Pattern.compile("(.+?)( Battery)? \\((\\w+)\\)");

    public static BatteryType of(MachineDefinition definition) {
        CompoundTag parameters = definition.parameters();
        Matcher name = NAME.matcher(definition.displayName());
        if (!name.matches()) throw new IllegalStateException("This does not look like a battery: " + definition.displayName());
        long size = parameters.getLong("gt.input");
        return new BatteryType(
                definition,
                name.group(1).toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_'),
                name.group(3).toLowerCase(Locale.ROOT),
                BatteryLook.of(definition.originalClass()),
                EnergyType.ofOriginal(parameters.getString("gt.energy.accepted")),
                BatteryCell.of(parameters.getLong("gt.capacity"), size),
                parameters.getString("gt.material"),
                parameters.getFloat("gt.hardness"),
                parameters.getFloat("gt.resistance"),
                parameters.getInt("gt.color"));
    }

    /** Its identifier, such as {@code battery/lead_acid/lv}. It ends up in saved worlds, so it must not change. */
    public String path() {
        return "battery/" + chemistry + "/" + tier;
    }
}
