package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.function.Predicate;

import static gregtech.recipe.FormRecipe.Portion.of;

/** What a crusher does: ores, gems into the next smaller size, and stone. */
public final class CrusherRecipes {
    private static final String MAP = "gt.recipe.crusher";
    private static final long ENERGY_PER_TICK = 16;
    private static final long GEM_DURATION_PER_UNIT = 256;
    private static final long ROCK_DURATION_PER_UNIT = 16;
    private static final Predicate<Material> ANY = material -> true;

    private static final FormRecipes GEMS = new FormRecipes(List.of(
            splitting("gemLegendary", 2, "gemExquisite"),
            splitting("gemExquisite", 2, "gemFlawless"),
            splitting("gemFlawless", 2, "gem"),
            splitting("gem", 2, "gemFlawed"),
            splitting("gemFlawed", 2, "gemChipped"),
            splitting("bouleGt", 4, "gem")));

    /** The original asks the fixed recipes first. */
    public static final RecipeMap CRUSHER = RecipeMap.of(MAP, List.of(
            ExportedRecipes.of(MAP),
            new Grinding.Builder(ROCK_DURATION_PER_UNIT).add(ANY, "rockGt").build(),
            new Grinding.Builder(GEM_DURATION_PER_UNIT).add(ANY, "gemChipped").build(),
            GEMS,
            new CrusherOres()));

    private CrusherRecipes() {}

    private static FormRecipe splitting(String gem, int count, String smallerGem) {
        return new FormRecipe(List.of(of(gem, 1)), List.of(of(smallerGem, count).certain()), OutputMaterial.SAME,
                ENERGY_PER_TICK, GEM_DURATION_PER_UNIT, material -> !material.hasTag(MaterialTags.ANTIMATTER));
    }
}
