package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static gregtech.recipe.FormRecipe.Portion.of;

/**
 * What a hammer can do on an anvil.
 *
 * <p>Recipes with a chance for scrap, such as ingots into plates, are still missing, because {@link MachineRecipe}
 * cannot express chances. All bending on the small side is of that kind.
 */
public final class AnvilRecipes {
    private static final Predicate<Material> ANY_MATTER = material -> !material.hasTag(MaterialTags.ANTIMATTER);
    private static final Predicate<Material> GRINDABLE =
            ANY_MATTER.and(material -> material.hasTag(MaterialTags.GRINDABLE));
    private static final Predicate<Material> BENDABLE =
            ANY_MATTER.and(material -> material.hasTag(MaterialTags.SMITHABLE));
    private static final Predicate<Material> FORGEABLE = BENDABLE
            .and(material -> !material.hasTag(MaterialTags.FLAMMABLE) && !material.hasTag(MaterialTags.COATED))
            .and(AnvilRecipes::survivesForging);

    private static final List<FormRecipe> HAMMERING = List.of(
            grinding(ANY_MATTER, of("rockGt", 1), of("dustSmall", 9)),
            grinding(GRINDABLE.and(AnvilRecipes::survivesCrushing),
                    of("oreRaw", 1), of("crushed", 1), of("crushedTiny", 6)),
            grinding(GRINDABLE, of("crushed", 1), of("dust", 1), of("dustDiv72", 9)),
            grinding(GRINDABLE, of("crushedPurified", 1), of("dust", 1), of("dustDiv72", 18)),
            grinding(GRINDABLE, of("crushedCentrifuged", 1), of("dust", 1), of("dustDiv72", 27)),
            grinding(GRINDABLE, of("crushedTiny", 1), of("dustDiv72", 9)),
            grinding(GRINDABLE, of("crushedPurifiedTiny", 1), of("dustDiv72", 10)),
            grinding(GRINDABLE, of("crushedCentrifugedTiny", 1), of("dustDiv72", 11)),

            joining("ingot", "ingot", "ingotDouble"),
            joining("ingot", "ingotDouble", "ingotTriple"),
            joining("ingot", "ingotTriple", "ingotQuadruple"),
            joining("ingot", "ingotQuadruple", "ingotQuintuple"),
            joining("ingotDouble", "ingotDouble", "ingotQuadruple"),
            joining("ingotDouble", "ingotTriple", "ingotQuintuple"),
            joining("plate", "plate", "plateDouble"),
            joining("plate", "plateDouble", "plateTriple"),
            joining("plate", "plateTriple", "plateQuadruple"),
            joining("plate", "plateQuadruple", "plateQuintuple"),
            joining("plateDouble", "plateDouble", "plateQuadruple"),
            joining("plateDouble", "plateTriple", "plateQuintuple"),
            joining("stick", "stick", "stickLong"),
            shaping(ANY_MATTER, List.of(of("ring", 2), of("ring", 2)), of("chain", 1)),

            shaping(FORGEABLE, List.of(of("plateCurved", 1)), of("plate", 1)),
            shaping(FORGEABLE, List.of(of("casingSmall", 1)), of("railGt", 2)),
            shaping(ANY_MATTER, List.of(of("gemLegendary", 1)), of("gemExquisite", 2)),
            shaping(ANY_MATTER, List.of(of("gemExquisite", 1)), of("gemFlawless", 2)),
            shaping(ANY_MATTER, List.of(of("gemFlawless", 1)), of("gem", 2)),
            shaping(ANY_MATTER, List.of(of("gem", 1)), of("gemFlawed", 2)),
            shaping(ANY_MATTER, List.of(of("gemFlawed", 1)), of("gemChipped", 2)),
            shaping(ANY_MATTER, List.of(of("gemChipped", 1)), of("dustSmall", 1)));

    private static final List<FormRecipe> WIDE_BENDING = List.of(
            shaping(BENDABLE, List.of(of("plate", 1)), of("plateCurved", 1)),
            shaping(BENDABLE, List.of(of("stickLong", 1)), of("spring", 1)));

    /** Hitting the top of the anvil. */
    public static final RecipeMap HAMMER = new RecipeMap("anvil", 2, 2, List.copyOf(HAMMERING));
    /** Hitting the side below the wide end. */
    public static final RecipeMap BEND_BIG = new RecipeMap("anvil.bend.big", 2, 2, List.copyOf(WIDE_BENDING));

    private AnvilRecipes() {}

    /** Whether an anvil has any use for the item. */
    public static boolean accepts(ItemStack stack) {
        return Stream.of(HAMMERING, WIDE_BENDING).flatMap(List::stream).anyMatch(recipe -> recipe.accepts(stack));
    }

    private static FormRecipe grinding(Predicate<Material> condition, Portion input, Portion... outputs) {
        return new FormRecipe(List.of(input), List.of(outputs), OutputMaterial.GROUND, 16, 16, condition);
    }

    private static FormRecipe joining(String first, String second, String result) {
        return shaping(FORGEABLE, List.of(of(first, 1), of(second, 1)), of(result, 1));
    }

    private static FormRecipe shaping(Predicate<Material> condition, List<Portion> inputs, Portion output) {
        return new FormRecipe(inputs, List.of(output), OutputMaterial.SAME, 64, 64, condition);
    }

    private static boolean survivesCrushing(Material material) {
        return material.resultOf(ProcessingStep.CRUSHING).material().equals(material.name());
    }

    private static boolean survivesForging(Material material) {
        MaterialAmount result = material.resultOf(ProcessingStep.FORGING);
        return result.material().equals(material.name()) && result.amount() >= MaterialUnits.UNIT;
    }
}
