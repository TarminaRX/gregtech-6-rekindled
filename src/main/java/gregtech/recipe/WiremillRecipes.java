package gregtech.recipe;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SMITHABLE;
import static gregtech.recipe.FormingRules.SOLID;

/**
 * What a wiremill does: it draws rods into fine wire and ingots into electric wires.
 *
 * <p>The original also has a rule for the form "compressed", which only exists with other mods.
 */
public final class WiremillRecipes {
    public static final RecipeMap WIREMILL = RecipeMap.of("gt.recipe.wiremill", List.of(
            new FormingRules(128, SOLID.and(SMITHABLE))
                    .add("stick", "wireFine", 4, EASY_DURATION / 2)
                    .add("stickLong", "wireFine", 8, EASY_DURATION)
                    .add("ingot", "wireGt01", 2, EASY_DURATION)
                    .build()));

    private WiremillRecipes() {}
}
