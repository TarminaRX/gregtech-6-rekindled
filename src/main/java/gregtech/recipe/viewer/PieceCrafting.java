package gregtech.recipe.viewer;

import com.google.common.base.Suppliers;
import gregtech.material.Material;
import gregtech.recipe.pieces.PieceRule;
import gregtech.recipe.pieces.PieceRules;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Joining and splitting pieces in a crafting grid, found for one item at a time. There are tens of thousands of these, and
 * the game only knows a single recipe for all of them, see {@link PieceRules}.
 */
public final class PieceCrafting {
    /**
     * Every item by what it is. Ores of one material in every kind of stone are the same piece, and a few items count as a
     * form that is not their own, such as rocks with ore in them.
     */
    private static final Supplier<Map<Content, List<Item>>> ITEMS = Suppliers.memoize(PieceCrafting::findItems);

    private PieceCrafting() {}

    /** Recipes that make this item. */
    public static List<PieceRules.Example> producing(ItemStack result) {
        return MaterialItemLookup.contentOf(result).stream().flatMap(content -> PieceRules.all().stream()
                .filter(rule -> rule.output().equals(content.form()))
                .flatMap(rule -> piecesOf(new Content(rule.input(), content.material()))
                        .flatMap(piece -> example(rule, piece, content.material())))).toList();
    }

    /** Recipes that take this item. */
    public static List<PieceRules.Example> using(ItemStack piece) {
        return MaterialItemLookup.contentOf(piece).stream().flatMap(content -> PieceRules.all().stream()
                .filter(rule -> rule.input().equals(content.form()))
                .flatMap(rule -> example(rule, piece.getItem(), content.material()))).toList();
    }

    private static Stream<PieceRules.Example> example(PieceRule rule, Item piece, Material material) {
        ItemStack output = rule.resultFor(material);
        if (output.isEmpty()) return Stream.empty();
        return Stream.of(new PieceRules.Example(new ItemStack(piece, rule.inputCount()), output, rule.slotsBefore()));
    }

    private static Stream<Item> piecesOf(Content content) {
        return ITEMS.get().getOrDefault(content, List.of()).stream();
    }

    private static Map<Content, List<Item>> findItems() {
        Map<Content, List<Item>> all = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            MaterialItemLookup.contentOf(new ItemStack(item)).ifPresent(content -> all.computeIfAbsent(content, any -> new ArrayList<>(1)).add(item));
        }
        return Map.copyOf(all);
    }
}
