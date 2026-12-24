package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/**
 * Unpacks them again. In the original it also opens bags and crates of random loot, which do not exist yet. Those need
 * empty output slots.
 */
public final class UnboxinatorRecipes {
    private static final String MAP = "gt.recipe.unboxinator";

    public static final RecipeMap UNBOXINATOR = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), BoxingRules.unpacking()));

    private UnboxinatorRecipes() {}
}
