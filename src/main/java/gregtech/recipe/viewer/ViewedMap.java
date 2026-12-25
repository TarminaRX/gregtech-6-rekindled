package gregtech.recipe.viewer;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeMapSettings;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/**
 * One page of the recipe viewer, which is a recipe map in nearly all cases.
 *
 * @param settings  slots, tanks, screen and title
 * @param look      what NEI wrote below the screen
 * @param examples     every recipe, made as the stream gets there
 * @param explanations what NEI showed only to explain something, written by hand in the original
 * @param special      the original's "special value" of a recipe, which only a few maps have
 * @param slotOf       the slot of each ingredient, where the original leaves some empty
 * @param catalysts what does these recipes, made when first needed
 */
public record ViewedMap(RecipeMapSettings settings, NeiLook look, Function<Level, Stream<MachineRecipe>> examples,
                        Function<Level, Stream<MachineRecipe>> explanations, ToLongFunction<MachineRecipe> special,
                        IntUnaryOperator slotOf, Supplier<List<ItemStack>> catalysts) {

    /** Full name in the original, such as {@code gt.recipe.compressor}. */
    public String name() {
        return settings.name();
    }

    /** The last part of the name, such as {@code compressor}, or {@code furnace} for {@code mc.recipe.furnace}. */
    public String path() {
        String name = settings.name();
        return name.substring(name.indexOf(".recipe.") + ".recipe.".length());
    }
}
