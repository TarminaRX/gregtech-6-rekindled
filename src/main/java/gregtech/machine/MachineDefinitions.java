package gregtech.machine;

import com.google.gson.reflect.TypeToken;
import gregtech.material.ReferenceDataLoader;

import java.util.List;
import java.util.function.Predicate;

/** Finds machines in the data exported from the original mod. */
public final class MachineDefinitions {
    private static final List<MachineDefinition> ALL =
            ReferenceDataLoader.read("machines.json", new TypeToken<List<MachineDefinition>>() {});

    private MachineDefinitions() {}

    /** @param className class in the original mod, without its package */
    public static List<MachineDefinition> ofClass(String className, Predicate<MachineDefinition> filter) {
        List<MachineDefinition> found = ALL.stream()
                .filter(machine -> machine.originalClass().endsWith("." + className))
                .filter(filter)
                .toList();
        if (found.isEmpty()) throw new IllegalStateException("No machine of the class " + className);
        return found;
    }
}
