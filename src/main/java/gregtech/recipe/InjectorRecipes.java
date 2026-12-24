package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** Presses fluids and dust into things. The same dust or fluid is part of several recipes, so it has to choose. */
public final class InjectorRecipes {
    private static final String MAP = "gt.recipe.injector";

    public static final RecipeMap INJECTOR = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP))));

    private InjectorRecipes() {}
}
