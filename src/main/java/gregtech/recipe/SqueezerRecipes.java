package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;
import gregtech.recipe.exported.ExportedRecipe;

import java.util.List;

/** What a squeezer does: the material in plants, and the juice of everything else. */
public final class SqueezerRecipes {
    private static final String MAP = "gt.recipe.squeezer";
    static final String PLANT_FORMS = "plantGt";

    /** The original asks the fixed recipes first. */
    public static final RecipeMap SQUEEZER = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP, SqueezerRecipes::isNoPlant), new SqueezingPlants()));

    private SqueezerRecipes() {}

    private static boolean isNoPlant(ExportedRecipe recipe) {
        String form = recipe.inputs().getFirst().prefix();
        return form == null || !form.startsWith(PLANT_FORMS);
    }
}
