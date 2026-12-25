package gregtech.tooltip;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.recipe.pieces.PieceRule;
import gregtech.recipe.pieces.PieceRules;

import java.util.List;

/** How many pieces of an item a crafting grid joins or splits, for the tooltip: one for each rule that gives something. */
final class PieceAmounts {
    private static final List<PieceRule> RULES = PieceRules.all();

    private PieceAmounts() {}

    /** Sorted, and with repeats, as the original lists them. */
    static List<Integer> of(MaterialForm form, Material material) {
        return RULES.stream().filter(rule -> rule.input().equals(form) && !rule.resultFor(material).isEmpty())
                .map(PieceRule::inputCount).sorted().toList();
    }
}
