package gregtech.recipe;

import java.util.List;

/**
 * Writes down what a thing looks like. All of the exported recipes are examples for the recipe viewer.
 */
public final class VisualScannerRecipes {
    public static final RecipeMap VISUAL_SCANNER = RecipeMap.of("gt.recipe.scannervisuals", List.of(new VisualScannerSource()));

    private VisualScannerRecipes() {}
}
