package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/**
 * Lets fluids set in the cold, and freezes iron.
 *
 * <p>A selector tag says what water becomes, and wet logs freeze as well. What is made of iron stays in its form, like in a
 * polarizer. No fluid is part of that, and there is only one slot, so recipes never clash.
 */
public final class FreezerRecipes {
    private static final String MAP = "gt.recipe.freezer";
    private static final long DURATION_PER_UNIT = 144;

    public static final RecipeMap FREEZER = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), new MaterialSwapRecipes()
            .add(PolarizerRecipes.anyIron(), MaterialCatalog.get().material("FrozenIron"), 128, DURATION_PER_UNIT)));

    private FreezerRecipes() {}
}
