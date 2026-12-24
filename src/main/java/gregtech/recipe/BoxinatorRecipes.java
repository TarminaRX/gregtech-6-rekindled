package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** Packs things into boxes, stacks and blocks. The number on a selector tag says into what. */
public final class BoxinatorRecipes {
    private static final String MAP = "gt.recipe.boxinator";

    public static final RecipeMap BOXINATOR = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), BoxingRules.packing()));

    private BoxinatorRecipes() {}
}
