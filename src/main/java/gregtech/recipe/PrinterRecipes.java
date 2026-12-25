package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/**
 * Prints what is on a USB stick. All but one of the exported recipes are examples for the recipe viewer. The one that is
 * real makes a manual, and waits for the books of the original.
 */
public final class PrinterRecipes {
    private static final String MAP = "gt.recipe.printer";
    public static final RecipeMap PRINTER = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), new PrinterSource()));

    private PrinterRecipes() {}
}
