package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.MaterialItemLookup;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static gregtech.recipe.FormRecipe.Portion.of;

/**
 * What a compressor does: dust becomes gem plates, and nine units of metal become a dense plate.
 *
 * <p>The original also has rules for the forms "compressed" and "plateSteamcraft", which only exist with other mods.
 */
public final class CompressorRecipes {
    private static final String MAP = "gt.recipe.compressor";
    private static final long ENERGY_PER_TICK = 16;
    private static final long HARD_DURATION_PER_UNIT = 256;
    /** Tool quality does not matter for these. */
    private static final long EASY_DURATION_PER_UNIT = 16;

    private static final Predicate<Material> EASY =
            material -> material.hasTag(MaterialTags.FURNACE) || material.hasTag(MaterialTags.SOFT);
    private static final Predicate<Material> PRESSABLE =
            material -> !material.hasTag(MaterialTags.ANTIMATTER) && !material.hasTag(MaterialTags.COATED);
    /** Ice becomes a block. Energium has large gems, but they are batteries, which do not exist yet. */
    private static final Set<String> WITHOUT_GEM_PLATES = Set.of("Ice", "EnergiumRed", "EnergiumCyan");
    /** Gem plates of the others are cut from large gems. */
    private static final Predicate<Material> MAKES_GEM_PLATES = PRESSABLE
            .and(material -> !material.hasTag(MaterialTags.LAYERED) && !WITHOUT_GEM_PLATES.contains(material.name()))
            .and(material -> Stream.of("gemLegendary", "gemExquisite", "gemFlawless", "bouleGt")
                    .allMatch(gem -> MaterialItemLookup.stack(gem, material, 1).isEmpty()));

    /** The original registers the gem plates of these two under both names. */
    private static final Predicate<Material> GEM_PLATES_COUNT_AS_PLATES =
            material -> Set.of("Lazurite", "Sodalite").contains(material.name());

    private static final FormRecipes RULES = new FormRecipes(Stream.of(
            pressing(of("dust", 1), of("plateGem", 1), 1, MAKES_GEM_PLATES),
            pressing(of("plate", 9), of("plateDense", 1), 9, PRESSABLE),
            pressing(of("plateGem", 9), of("plateDense", 1), 9, GEM_PLATES_COUNT_AS_PLATES),
            pressing(of("plateTriple", 3), of("plateDense", 1), 9, PRESSABLE),
            pressing(of("blockPlate", 1), of("plateDense", 1), 9, PRESSABLE),
            pressing(of("blockSolid", 1), of("plateDense", 1), 9, PRESSABLE)
    ).flatMap(List::stream).toList());

    /** The original asks the fixed recipes first. */
    public static final RecipeMap COMPRESSOR = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), RULES));

    private CompressorRecipes() {}

    /** @param units how much material is in it */
    private static List<FormRecipe> pressing(Portion input, Portion output, int units, Predicate<Material> condition) {
        return List.of(
                new FormRecipe(List.of(input), List.of(output.certain()), OutputMaterial.SAME,
                        ENERGY_PER_TICK, HARD_DURATION_PER_UNIT, condition.and(EASY.negate())),
                new FormRecipe(List.of(input), List.of(output.certain()), OutputMaterial.SAME,
                        ENERGY_PER_TICK, material -> EASY_DURATION_PER_UNIT * units, condition.and(EASY)));
    }
}
