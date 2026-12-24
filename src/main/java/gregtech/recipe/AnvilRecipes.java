package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.ProcessingStep;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.recipe.FormRecipe.Product;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static gregtech.recipe.FormRecipe.Portion.of;

/** What a hammer can do on an anvil. Work that removes metal leaves scrap, and some of it gets lost. */
public final class AnvilRecipes {
    private static final Predicate<Material> ANY_MATTER = material -> !material.hasTag(MaterialTags.ANTIMATTER);
    private static final Predicate<Material> GRINDABLE =
            ANY_MATTER.and(material -> material.hasTag(MaterialTags.GRINDABLE));
    private static final Predicate<Material> BENDABLE =
            ANY_MATTER.and(material -> material.hasTag(MaterialTags.SMITHABLE));
    private static final Predicate<Material> FLATTENABLE = BENDABLE
            .and(material -> !material.hasTag(MaterialTags.COATED))
            .and(AnvilRecipes::survivesForging);
    private static final Predicate<Material> FORGEABLE =
            FLATTENABLE.and(material -> !material.hasTag(MaterialTags.FLAMMABLE));

    /** Chance of each piece of scrap. */
    private static final int SCRAP_CHANCE = 9000;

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

            cutting(FORGEABLE, of("chunkGt", 1), of("plateTiny", 1), 1),
            cutting(FORGEABLE, of("ingotDouble", 1), of("plate", 1), 9),
            cutting(FORGEABLE, of("ingotTriple", 1), of("plateDouble", 1), 9),
            cutting(FORGEABLE, of("ingotQuadruple", 1), of("plateTriple", 1), 9),
            cutting(FORGEABLE, of("ingotQuintuple", 1), of("plateQuadruple", 1), 9),
            cutting(FORGEABLE, of("plate", 1), of("casingSmall", 1), 4),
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
            cutting(BENDABLE, of("stick", 1), of("springSmall", 1), 2),
            shaping(BENDABLE, List.of(of("stickLong", 1)), of("spring", 1)));

    private static final List<FormRecipe> NARROW_BENDING = List.of(
            cutting(FLATTENABLE, of("plate", 1), of("foil", 2), 4),
            cutting(BENDABLE, of("stick", 1), of("ring", 1), 2));

    /** Hitting the top of the anvil. */
    public static final RecipeMap HAMMER = RecipeMap.of("gt.recipe.anvil", List.copyOf(HAMMERING));
    /** Hitting the side below the wide end. */
    public static final RecipeMap BEND_BIG = RecipeMap.of("gt.recipe.anvil.bend.big", List.copyOf(WIDE_BENDING));

    /** Hitting the side below the thin end. */
    public static final RecipeMap BEND_SMALL =
            RecipeMap.of("gt.recipe.anvil.bend.small", List.copyOf(NARROW_BENDING));

    private AnvilRecipes() {}

    /** Whether an anvil has any use for the item. */
    public static boolean accepts(ItemStack stack) {
        return Stream.of(HAMMERING, WIDE_BENDING, NARROW_BENDING).flatMap(List::stream)
                .anyMatch(recipe -> recipe.accepts(stack));
    }

    private static FormRecipe grinding(Predicate<Material> condition, Portion input, Portion... outputs) {
        List<Product> products = Stream.of(outputs).map(Portion::certain).toList();
        return new FormRecipe(List.of(input), products, OutputMaterial.GROUND, 16, 16, condition);
    }

    private static FormRecipe joining(String first, String second, String result) {
        return shaping(FORGEABLE, List.of(of(first, 1), of(second, 1)), of(result, 1));
    }

    private static FormRecipe shaping(Predicate<Material> condition, List<Portion> inputs, Portion output) {
        return new FormRecipe(inputs, List.of(output.certain()), OutputMaterial.SAME, 64, 64, condition);
    }

    /** Shaping that leaves scrap. */
    private static FormRecipe cutting(Predicate<Material> condition, Portion input, Portion output, int scrap) {
        List<Product> products = List.of(output.certain(), of("scrapGt", scrap).withChance(SCRAP_CHANCE));
        return new FormRecipe(List.of(input), products, OutputMaterial.SAME, 64, 64, condition);
    }

    private static boolean survivesCrushing(Material material) {
        return material.resultOf(ProcessingStep.CRUSHING).material().equals(material.name());
    }

    private static boolean survivesForging(Material material) {
        MaterialAmount result = material.resultOf(ProcessingStep.FORGING);
        return result.material().equals(material.name()) && result.amount() >= MaterialUnits.UNIT;
    }
}
