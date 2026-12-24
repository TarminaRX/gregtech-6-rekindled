package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/**
 * Cuts fine patterns with a lens.
 *
 * <p>The three modules that generate stone are the only thing that is left for the export. They are not used up, so
 * those recipes use nothing at all.
 */
public final class LaserEngraverRecipes {
    private static final String MAP = "gt.recipe.laserengraver";

    public static final RecipeMap LASER_ENGRAVER = RecipeMap.of(MAP, List.of(new LaserEngraving(),
            ExportedRecipes.of(MAP, recipe -> recipe.inputs().stream().allMatch(input -> input.count() == 0))));

    private LaserEngraverRecipes() {}
}
