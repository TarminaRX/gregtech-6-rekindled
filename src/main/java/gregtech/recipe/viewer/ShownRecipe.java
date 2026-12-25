package gregtech.recipe.viewer;

import gregtech.recipe.MachineRecipe;

/**
 * A recipe as the viewer shows it.
 *
 * @param map     whose page it is on
 * @param recipe  what a machine does
 * @param special the original's special value, 0 if the map has none
 */
public record ShownRecipe(ViewedMap map, MachineRecipe recipe, long special) {}
