package gregtech.recipe.viewer;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A recipe as the viewer shows it.
 *
 * <p>The original wrote "any wool" or "any plant fiber" as a single ingredient, and NEI went through all of them in turn.
 * The port has an item for each, and a recipe for each. Recipes that only differ in one ingredient come together here
 * again, and {@link #choices} has every item that fits that slot.
 *
 * @param map     whose page it is on
 * @param recipe  what a machine does, with the first choice in every slot
 * @param special the original's special value, 0 if the map has none
 * @param choices for each input of the recipe, every item that does the same, starting with the one in the recipe
 * @param isExplanation whether the original only showed it to explain something, and no machine does it
 */
public record ShownRecipe(ViewedMap map, MachineRecipe recipe, long special, List<List<ItemStack>> choices, boolean isExplanation) {

    public ShownRecipe {
        choices = choices.stream().map(List::copyOf).toList();
    }

    /** The recipe with another choice in its slot, which is what a machine with that item in it does. */
    public MachineRecipe withChoice(int slot, int choice) {
        List<RecipeInput> inputs = new ArrayList<>(recipe.inputs());
        inputs.set(slot, new RecipeInput(choices.get(slot).get(choice), inputs.get(slot).isKept()));
        return new MachineRecipe(inputs, recipe.outputs(), recipe.fluidInputs(), recipe.fluidOutputs(), recipe.energyPerTick(), recipe.duration());
    }
}
