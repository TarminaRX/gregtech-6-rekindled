package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** Mixes in the cold: iced tea, ice cream and cryotheum. With six slots and six tanks, there can be enough for several. */
public final class CryoMixerRecipes {
    private static final String MAP = "gt.recipe.cryomixer";

    public static final RecipeMap CRYO_MIXER = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP))));

    private CryoMixerRecipes() {}
}
