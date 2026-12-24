package gregtech.recipe;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SMITHABLE;
import static gregtech.recipe.FormingRules.SOLID;

/** What a roll former does: it shapes plates into rails. */
public final class RollFormerRecipes {
    public static final RecipeMap ROLL_FORMER = RecipeMap.of("gt.recipe.rollformer", List.of(
            new FormingRules(64, SOLID.and(SMITHABLE)).add("plate", "railGt", 4, EASY_DURATION).build()));

    private RollFormerRecipes() {}
}
