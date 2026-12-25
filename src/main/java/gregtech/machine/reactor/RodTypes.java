package gregtech.machine.reactor;

import gregtech.machine.MachineDefinition;
import gregtech.machine.MachineDefinitions;
import gregtech.machine.reactor.RodType.FuelNumbers;
import gregtech.machine.reactor.RodType.Kind;
import net.minecraft.nbt.CompoundTag;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** All kinds of rods with the numbers of the original. */
public final class RodTypes {
    private static final Map<Integer, RodType> BY_NUMBER = load();

    private RodTypes() {}

    /** By their number in the original, in its order. */
    public static Map<Integer, RodType> all() {
        return BY_NUMBER;
    }

    /** @throws IllegalArgumentException if there is none with this number */
    public static RodType get(int number) {
        RodType type = BY_NUMBER.get(number);
        if (type == null) throw new IllegalArgumentException("No reactor rod has the number " + number);
        return type;
    }

    private static Map<Integer, RodType> load() {
        Map<Integer, RodType> types = new LinkedHashMap<>();
        for (Kind kind : Kind.values()) {
            for (MachineDefinition machine : MachineDefinitions.ofClass(kind.originalClass(), machine -> true)) types.put(machine.id(), create(machine, kind));
        }
        types.values().forEach(type -> {
            if (type.successor() != 0 && !types.containsKey(type.successor())) throw new IllegalStateException("Nothing comes after " + type);
        });
        return Collections.unmodifiableMap(types);
    }

    private static RodType create(MachineDefinition machine, Kind kind) {
        CompoundTag numbers = machine.parameters();
        FuelNumbers fuel = kind != Kind.FUEL ? null : new FuelNumbers(numbers.getInt("gt.nuclear.self"), numbers.getInt("gt.nuclear.other"),
                numbers.getInt("gt.nuclear.div"), numbers.getInt("gt.nuclear.max"));
        return new RodType(machine.id(), kind, fuel, numbers.getLong("gt.maxdurability"), numbers.getInt("gt.nuclear.loss"), numbers.getInt("gt.value"));
    }
}
