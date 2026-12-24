package gregtech.recipe;

import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SOLID;
import static gregtech.recipe.FormingRules.without;

/** What a lathe does: it turns ingots and gems into rods, bolts into screws and gem plates into lenses. */
public final class LatheRecipes {
    private static final String MAP = "gt.recipe.lathe";
    private static final long HARD_DURATION_PER_UNIT = 64;

    /** Plywood and the like would come apart. */
    private static final FormRecipes OF_ONE_PIECE = new FormingRules(HARD_DURATION_PER_UNIT, SOLID.and(material -> !material.hasTag(MaterialTags.LAYERED)))
            .add("nugget", "round", 1, EASY_DURATION / 9)
            .add("gem", "stick", 1, EASY_DURATION)
            .add("ingot", "stick", 1, EASY_DURATION)
            .add("billet", "stick", 1, EASY_DURATION)
            .add("bouleGt", "stickLong", 3, EASY_DURATION * 4)
            .add("gemChipped", "bolt", 1, EASY_DURATION / 4)
            .add("gemFlawed", "bolt", 3, EASY_DURATION / 2)
            .build();

    /** A plate becomes a ring right away if there is no lens in between. */
    private static final FormRecipes OF_ANYTHING_SOLID = new FormingRules(HARD_DURATION_PER_UNIT, SOLID)
            .add("bolt", "screw", 1, EASY_DURATION / 8)
            .add("plateGem", "lens", 1, EASY_DURATION)
            .add(Portion.of("plateGem", 1), Portion.of("ring", 1), EASY_DURATION, without("lens"))
            .add("lens", "ring", 1, EASY_DURATION)
            .build();

    /** The original asks the fixed recipes first. */
    public static final RecipeMap LATHE = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP),
            new LeftoverDust(OF_ONE_PIECE, RecipeOutput.CERTAIN), new LeftoverDust(OF_ANYTHING_SOLID, RecipeOutput.CERTAIN)));

    private LatheRecipes() {}
}
