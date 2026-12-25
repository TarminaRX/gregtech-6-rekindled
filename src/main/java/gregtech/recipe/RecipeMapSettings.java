package gregtech.recipe;

import com.google.gson.reflect.TypeToken;
import gregtech.material.ReferenceDataLoader;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What the export says about one kind of machine, apart from its recipes.
 *
 * @param name                 full name in the original, such as {@code gt.recipe.compressor}
 * @param displayName          title of the screen
 * @param minimalInputItems    how many slots have to be filled before the machine looks for a recipe
 * @param minimalInputFluids   the same for tanks
 * @param minimalInputs        the same for both together
 * @param gui                  where the original keeps the background of the screen
 * @param progressBarDirection from 0 to 7: right, left, down and up, first filling up and then emptying
 * @param progressBarAmount    how often the bar fills up during one job
 * @param fluidInputSizes      the most of each fluid that any recipe takes, by the fluid's original name
 */
public record RecipeMapSettings(
        String name, String displayName, int inputSlots, int outputSlots, int fluidInputSlots, int fluidOutputSlots,
        int minimalInputItems, int minimalInputFluids, int minimalInputs, String gui,
        int progressBarDirection, int progressBarAmount, Map<String, Long> fluidInputSizes) {

    private static final List<RecipeMapSettings> IN_ORDER =
            List.copyOf(ReferenceDataLoader.read("recipe-maps.json", new TypeToken<List<RecipeMapSettings>>() {}));
    private static final Map<String, RecipeMapSettings> ALL =
            IN_ORDER.stream().collect(Collectors.toMap(RecipeMapSettings::name, Function.identity()));

    /** All of them, in the original's order. */
    public static List<RecipeMapSettings> all() {
        return IN_ORDER;
    }

    /** @param name full name in the original */
    public static RecipeMapSettings of(String name) {
        RecipeMapSettings settings = ALL.get(name);
        if (settings == null) throw new IllegalArgumentException("Unknown recipe map: " + name);
        return settings;
    }

    /** Whether there is so little that no recipe can match. It keeps machines with only a mold in them from searching. */
    boolean areTooFew(MachineInputs inputs) {
        return inputs.itemCount() < minimalInputItems || inputs.fluidCount() < minimalInputFluids
                || inputs.itemCount() + inputs.fluidCount() < minimalInputs;
    }
}
