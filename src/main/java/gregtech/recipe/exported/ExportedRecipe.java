package gregtech.recipe.exported;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One recipe as the exporter wrote it. The component names match the JSON keys.
 *
 * @param outputs a missing one is null and stands for a slot that stays empty
 * @param chances one for each output, out of 10000
 * @param eut     energy per tick
 * @param enabled whether the original really uses it
 * @param fake    whether it only explains something in the recipe viewer
 */
public record ExportedRecipe(List<Stack> inputs, List<@Nullable Stack> outputs, List<Integer> chances,
                             List<Fluid> fluidInputs, List<Fluid> fluidOutputs, long eut, long duration, boolean enabled, boolean fake) {
    /**
     * @param item     name in the original
     * @param meta     damage value, or {@link gregtech.registry.OldItems#ANY_META}
     * @param prefix   its form, if it is made of one material
     * @param material its material, if it has a form
     * @param count    0 for ingredients that stay in the machine
     * @param nbt      other data of the original
     */
    public record Stack(String item, int meta, @Nullable String prefix, @Nullable String material, int count, @Nullable String nbt) {
        private static final Pattern NAME = Pattern.compile("\\{display:\\{Name:\"([^\"]+)\"}}");

        /** The name that canned food gets. Other names in the export only explain fake recipes to NEI. */
        Optional<String> customName() {
            return nbt == null || !item.equals("gregtech:gt.multiitem.cans") ? Optional.empty() : Optional.of(NAME.matcher(nbt)).filter(Matcher::matches).map(name -> name.group(1));
        }
    }

    /** @param fluid name in the original */
    public record Fluid(String fluid, int amount) {}
}
