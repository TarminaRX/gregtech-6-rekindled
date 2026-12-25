package gregtech.recipe;

import java.util.List;

/** Does what a crafting grid does, by a plan on a USB stick. */
public final class AutocrafterRecipes {
    public static final RecipeMap AUTOCRAFTER = RecipeMap.of("gt.recipe.autocrafting", List.of(new BlueprintCrafting()));

    private AutocrafterRecipes() {}
}
