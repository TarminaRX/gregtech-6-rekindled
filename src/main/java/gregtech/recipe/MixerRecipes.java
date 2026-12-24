package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** What a mixer does. 61,593 of its 64,245 recipes are for construction foam and concrete, so those are rules. */
public final class MixerRecipes {
    private static final String MAP = "gt.recipe.mixer";
    private static final int INGREDIENTS = 3;

    public static final RecipeMap MIXER = RecipeMap.of(MAP, List.of(new ClashingRecipes(
            exported(), new FoamRecipes(), new ConcreteRecipes())));

    private MixerRecipes() {}

    /** Those that follow no rule. */
    static ExportedRecipes exported() {
        return ExportedRecipes.of(MAP, recipe -> !isFoam(recipe) && !isConcrete(recipe));
    }

    private static boolean isFoam(ExportedRecipe recipe) {
        return recipe.inputs().size() == INGREDIENTS && !recipe.fluidOutputs().isEmpty()
                && recipe.fluidOutputs().getFirst().fluid().contains("foam");
    }

    private static boolean isConcrete(ExportedRecipe recipe) {
        return recipe.inputs().size() == INGREDIENTS && !recipe.outputs().isEmpty()
                && "Concrete".equals(recipe.outputs().getFirst().material());
    }
}
