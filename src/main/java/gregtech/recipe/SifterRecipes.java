package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipes;
import gregtech.recipe.exported.ExportedRecipe;

import java.util.List;
import java.util.Set;

/** What a sifter does: ore in loose ground, gems between purified ore, and what is hidden in soil. */
public final class SifterRecipes {
    private static final String MAP = "gt.recipe.sifter";
    private static final Set<String> PURIFIED = Set.of("crushedPurified", "crushedPurifiedTiny");
    /** Purified ores with recipes of their own: tin hides zircon, dolomite hides bones, and quartz comes out differently. */
    private static final Set<String> SPECIAL_ORES = Set.of("Asbestos", "Tin", "Cassiterite", "Bone", "Dolomite",
            "CertusQuartz", "ChargedCertusQuartz", "NetherQuartz", "VoidQuartz", "MilkyQuartz", "Fluix");

    /** The original asks the fixed recipes first. */
    public static final RecipeMap SIFTER = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP, SifterRecipes::followsNoRule), new SiftingLooseOres(), new SiftingGems()));

    private SifterRecipes() {}

    private static boolean followsNoRule(ExportedRecipe recipe) {
        String form = recipe.inputs().getFirst().prefix();
        if (form == null) return true;
        if (PURIFIED.contains(form)) return SPECIAL_ORES.contains(recipe.inputs().getFirst().material());
        return !form.startsWith("ore");
    }
}
