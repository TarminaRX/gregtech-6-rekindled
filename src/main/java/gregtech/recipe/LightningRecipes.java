package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** What needs lightning, such as charged certus quartz and hydrogen peroxide. */
public final class LightningRecipes {
    private static final String MAP = "gt.recipe.lightning";

    public static final RecipeMap LIGHTNING = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP))));

    private LightningRecipes() {}
}
