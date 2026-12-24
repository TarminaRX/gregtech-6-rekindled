package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.exported.ExportedRecipes;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static gregtech.recipe.FormRecipe.Portion.of;

/** What a sanding machine does: it sharpens tool heads, and grinds lenses and rods. The original's grindstone does the same. */
public final class SharpenerRecipes {
    private static final String MAP = "gt.recipe.sharpener";
    private static final long GRINDING_DURATION_PER_UNIT = 256;
    private static final long SHARPENING_DURATION_PER_UNIT = 16;
    /** Some of what is ground off flies away. */
    private static final int DUST_CHANCE = 7500;

    private static final Predicate<Material> STONE = material -> material.hasTag(MaterialTags.STONE);

    private static final FormRecipes GRINDING = new FormRecipes(List.of(
            grinding("nugget", "round", 1, FormingRules.SOLID),
            grinding("plateGem", "lens", 1, FormingRules.SOLID),
            grinding("gem", "stick", 1, FormingRules.SOLID),
            grinding("ingot", "stick", 1, FormingRules.SOLID),
            grinding("billet", "stick", 1, FormingRules.SOLID),
            grinding("gemChipped", "toolHeadArrow", 2, FormingRules.SOLID),
            grinding("rockGt", "toolHeadArrow", 8, FormingRules.SOLID.and(STONE))));

    private static final FormRecipes SHARPENING = new FormRecipes(Stream.of("Arrow", "Saw", "Chisel", "Sword", "Pickaxe",
            "Shovel", "Spade", "UniversalSpade", "Axe", "AxeDouble", "Hoe", "Sense", "Plow").map(SharpenerRecipes::sharpening).toList());

    /** The original asks the fixed recipes first. */
    public static final RecipeMap SHARPENER = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP),
            new LeftoverDust(GRINDING, DUST_CHANCE), new LeftoverDust(SHARPENING, RecipeOutput.CERTAIN)));

    private SharpenerRecipes() {}

    private static FormRecipe grinding(String input, String output, int count, Predicate<Material> condition) {
        return rule(input, output, count, GRINDING_DURATION_PER_UNIT, condition);
    }

    private static FormRecipe sharpening(String tool) {
        return rule("toolHeadRaw" + tool, "toolHead" + tool, 1, SHARPENING_DURATION_PER_UNIT, FormingRules.ANY_MATTER);
    }

    private static FormRecipe rule(String input, String output, int count, long durationPerUnit, Predicate<Material> condition) {
        return new FormRecipe(List.of(of(input, 1)), List.of(of(output, count).certain()), OutputMaterial.SAME,
                FormingRules.ENERGY_PER_TICK, durationPerUnit, condition);
    }
}
