package gregtech.recipe.exported;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One recipe as the exporter wrote it down. The names match the JSON keys.
 *
 * @param chances how likely each output is, see {@link gregtech.recipe.RecipeOutput}. There can be more than outputs
 * @param enabled whether the original really uses it
 * @param fake    whether it only explains something in the recipe viewer
 * @param eut     energy per tick
 */
public record OldRecipe(List<OldStack> inputs, List<OldStack> outputs, List<Integer> chances,
                        List<OldFluid> fluidInputs, List<OldFluid> fluidOutputs,
                        long eut, long duration, boolean enabled, boolean fake) {
    /**
     * @param item     name in the original, such as {@code minecraft:gravel}
     * @param meta     its damage value; {@link #ANY_META} stands for all of them
     * @param prefix   form of the material, or null if it is no material item
     * @param material the material, or null
     * @param count    0 means that it has to be there, but is not used up
     */
    public record OldStack(String item, int meta, @Nullable String prefix, @Nullable String material, int count) {
        public static final int ANY_META = 32767;
    }

    public record OldFluid(String fluid, int amount) {}
}
