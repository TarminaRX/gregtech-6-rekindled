package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** Splits things into their elements. Water, for example, is split with a selector tag, and helps to split salt. */
public final class ElectrolyzerRecipes {
    private static final String MAP = "gt.recipe.electrolyzer";

    public static final RecipeMap ELECTROLYZER = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP))));

    private ElectrolyzerRecipes() {}
}
