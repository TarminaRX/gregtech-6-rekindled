package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.registry.MaterialItemLookup;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Collects the rules of a machine that bends, rolls or turns one piece into others.
 *
 * <p>All of these machines treat materials alike: what is soft always takes the same time, and everything else takes
 * longer the more there is of it and the better tools it makes.
 */
final class FormingRules {
    static final long ENERGY_PER_TICK = 16;
    /** How long soft materials take for most things. */
    static final long EASY_DURATION = 16;

    /** Tool quality does not matter for these. */
    private static final Predicate<Material> EASY =
            material -> material.hasTag(MaterialTags.FURNACE) || material.hasTag(MaterialTags.SOFT);
    static final Predicate<Material> ANY_MATTER = material -> !material.hasTag(MaterialTags.ANTIMATTER);
    static final Predicate<Material> SOLID = ANY_MATTER.and(material -> !material.hasTag(MaterialTags.COATED));
    static final Predicate<Material> SMITHABLE = ANY_MATTER.and(material -> material.hasTag(MaterialTags.SMITHABLE));

    private final long hardDurationPerUnit;
    private final Predicate<Material> condition;
    private final List<FormRecipe> rules = new ArrayList<>();

    /**
     * @param hardDurationPerUnit ticks for one unit of a material that is not soft and has tool quality 0
     * @param condition           what every material has to meet
     */
    FormingRules(long hardDurationPerUnit, Predicate<Material> condition) {
        this.hardDurationPerUnit = hardDurationPerUnit;
        this.condition = condition;
    }

    FormingRules add(String input, String output, int count, long easyDuration) {
        return add(Portion.of(input, 1), Portion.of(output, count), easyDuration, material -> true);
    }

    FormingRules add(Portion input, Portion output, long easyDuration, Predicate<Material> extraCondition) {
        Predicate<Material> all = condition.and(extraCondition);
        rules.add(new FormRecipe(List.of(input), List.of(output.certain()), OutputMaterial.SAME,
                ENERGY_PER_TICK, hardDurationPerUnit, all.and(EASY.negate())));
        rules.add(new FormRecipe(List.of(input), List.of(output.certain()), OutputMaterial.SAME,
                ENERGY_PER_TICK, material -> easyDuration, all.and(EASY)));
        return this;
    }

    FormRecipes build() {
        return new FormRecipes(rules);
    }

    /** Whether there is no item in this form for a material. */
    static Predicate<Material> without(String form) {
        return material -> MaterialItemLookup.stack(form, material, 1).isEmpty();
    }
}
