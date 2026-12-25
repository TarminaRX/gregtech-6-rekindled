package gregtech.recipe;

import gregtech.recipe.exported.ExportedRecipe;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.Set;

/**
 * Soaks things in fluids. It needs nothing but time.
 *
 * <p>Of the original's 9,670 fixed recipes, 4,390 wash ores, 1,512 make paper out of wood and 378 dye or bleach blocks of
 * vanilla. Those are rules, and so is everything that turns one material into another.
 */
public final class BathRecipes {
    private static final String MAP = "gt.recipe.bath";
    private static final Set<String> DYEABLE_BLOCKS = Set.of("minecraft:wool", "minecraft:carpet", "minecraft:glass", "minecraft:glass_pane",
            "minecraft:hardened_clay", "minecraft:stained_glass", "minecraft:stained_glass_pane", "minecraft:stained_hardened_clay");

    /** Everything that needs a certain item and a certain fluid. */
    private static final CandidateSource[] ORDINARY = {
            ExportedRecipes.of(MAP, recipe -> !isOreWashing(recipe) && !isPaper(recipe) && !isDyeing(recipe)),
            new BathOreWashing(), new BathPaper(), new BathDyeing(), new BathSwaps(), new BathPlanks(true)};

    public static final RecipeMap BATH = RecipeMap.of(MAP, List.of(new ClashingRecipes(ORDINARY), new ClashingRecipes(new BathPlanks(false)), new BathTreatments(List.of(ORDINARY)), new BathPainting(List.of(ORDINARY))));

    private BathRecipes() {}

    private static boolean isOreWashing(ExportedRecipe recipe) {
        return outputForm(recipe).startsWith("crushedPurified");
    }

    /** The one from sugar cane is no rule. */
    private static boolean isPaper(ExportedRecipe recipe) {
        ExportedRecipe.Stack input = recipe.inputs().getFirst();
        return input.prefix() != null && input.prefix().startsWith("dust")
                && !recipe.outputs().isEmpty() && recipe.outputs().getFirst().item().equals("minecraft:paper");
    }

    private static boolean isDyeing(ExportedRecipe recipe) {
        return DYEABLE_BLOCKS.contains(recipe.inputs().getFirst().item());
    }

    private static String outputForm(ExportedRecipe recipe) {
        if (recipe.outputs().isEmpty() || recipe.outputs().getFirst() == null) return "";
        String form = recipe.outputs().getFirst().prefix();
        return form == null ? "" : form;
    }
}
