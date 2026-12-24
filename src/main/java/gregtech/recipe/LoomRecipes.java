package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;

/** What a loom does: cloth, ropes and armour from the export, and thick wires out of thin ones. */
public final class LoomRecipes {
    private static final String MAP = "gt.recipe.loom";

    public static final RecipeMap LOOM = RecipeMap.of(MAP, List.of(new ClashingRecipes(ExportedRecipes.of(MAP), new WireBundling())));

    private LoomRecipes() {}
}
