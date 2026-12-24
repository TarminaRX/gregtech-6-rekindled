package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SMITHABLE;
import static gregtech.recipe.FormingRules.SOLID;

/**
 * What a rolling mill does: it rolls ingots into plates of the same weight.
 *
 * <p>The original also has rules for the forms "compressed", "plateSteamcraft" and "sheetGt", which only exist with other
 * mods.
 */
public final class RollingMillRecipes {
    private static final String MAP = "gt.recipe.rollingmill";

    /** The original asks the fixed recipes first. */
    public static final RecipeMap ROLLING_MILL = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP),
            new FormingRules(256, SOLID.and(SMITHABLE))
                    .add("nugget", "plateTiny", 1, EASY_DURATION / 9)
                    .add("ingot", "plate", 1, EASY_DURATION)
                    .add("ingotDouble", "plateDouble", 1, EASY_DURATION * 2)
                    .add("ingotTriple", "plateTriple", 1, EASY_DURATION * 3)
                    .add("ingotQuadruple", "plateQuadruple", 1, EASY_DURATION * 4)
                    .add("ingotQuintuple", "plateQuintuple", 1, EASY_DURATION * 5)
                    .add("blockSolid", "plateDense", 1, EASY_DURATION * 9)
                    .add("plateCurved", "plate", 1, EASY_DURATION)
                    .build()));

    private RollingMillRecipes() {}
}
