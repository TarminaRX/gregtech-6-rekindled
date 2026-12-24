package gregtech.recipe;

import gregtech.recipe.FormRecipe.Portion;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SMITHABLE;

/** What a roll bender does: it bends plates, and rods and wires into rings and springs. */
public final class RollBenderRecipes {
    private static final String MAP = "gt.recipe.rollbender";

    /** The original asks the fixed recipes first, which are those for buckets. */
    public static final RecipeMap ROLL_BENDER = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP),
            new FormingRules(256, SMITHABLE)
                    .add("plate", "plateCurved", 1, EASY_DURATION)
                    .add("stick", "ring", 2, EASY_DURATION / 4)
                    .add("stickLong", "spring", 1, EASY_DURATION)
                    .add(Portion.of("wireFine", 2), Portion.of("springSmall", 1), EASY_DURATION / 4, material -> true)
                    .build()));

    private RollBenderRecipes() {}
}
