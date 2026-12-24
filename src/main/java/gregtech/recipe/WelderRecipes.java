package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** Joins pieces with a laser: ingots, rods and pipes by a rule, and the walls of large machines from the export. */
public final class WelderRecipes {
    private static final String MAP = "gt.recipe.welder";

    public static final RecipeMap WELDER = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP), new Welding())));

    private WelderRecipes() {}
}
