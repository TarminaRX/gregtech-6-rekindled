package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

/**
 * Finds out about seeds and crops. The original only knows the seeds of IndustrialCraft and the saplings of Forestry. It
 * does nothing with those of vanilla and has no recipe of its own, so there is nothing to do until those mods are supported.
 */
public final class PlantalyzerRecipes {
    public static final RecipeMap PLANTALYZER = ExportedRecipes.map("gt.recipe.plantalyzer");

    private PlantalyzerRecipes() {}
}
