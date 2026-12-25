package gregtech.recipe.viewer;

import gregtech.material.Material;
import gregtech.recipe.pieces.PieceRule;
import gregtech.recipe.pieces.PieceRules;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.stream.Stream;

/**
 * Joining and splitting pieces in a crafting grid, found for one item at a time. There are tens of thousands of these, and
 * the game only knows a single recipe for all of them, see {@link PieceRules}.
 */
public final class PieceCrafting {
    private PieceCrafting() {}

    /** Recipes that make this item. */
    public static List<PieceRules.Example> producing(ItemStack result) {
        return MaterialItemLookup.contentOf(result).stream().flatMap(content -> PieceRules.all().stream()
                .filter(rule -> rule.output().equals(content.form()))
                .flatMap(rule -> example(rule, content.material()))).toList();
    }

    /** Recipes that take this item. */
    public static List<PieceRules.Example> using(ItemStack piece) {
        return MaterialItemLookup.contentOf(piece).stream().flatMap(content -> PieceRules.all().stream()
                .filter(rule -> rule.input().equals(content.form()))
                .flatMap(rule -> example(rule, content.material()))).toList();
    }

    private static Stream<PieceRules.Example> example(PieceRule rule, Material material) {
        ItemStack input = MaterialItemLookup.stack(rule.input().name(), material, rule.inputCount());
        ItemStack output = rule.resultFor(material);
        if (input.isEmpty() || output.isEmpty()) return Stream.empty();
        return Stream.of(new PieceRules.Example(input, output, rule.slotsBefore()));
    }
}
