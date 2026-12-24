package gregtech.recipe;

import java.util.List;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.SMITHABLE;

/** What a cluster mill does: it rolls plates into foil. */
public final class ClusterMillRecipes {
    public static final RecipeMap CLUSTER_MILL = RecipeMap.of("gt.recipe.clustermill", List.of(
            new FormingRules(256, SMITHABLE).add("plate", "foil", 4, EASY_DURATION).build()));

    private ClusterMillRecipes() {}
}
