package gregtech.recipe.pieces;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * All rules for joining and splitting pieces, in the order of the original. The order of those for a single piece decides
 * where in the grid it has to lie.
 */
public final class PieceRules {
    private static final int GRID_SIZE = 9;
    private static final int LARGEST_WIRE = 16;

    /** One rule applied to one material, for a recipe viewer. */
    public record Example(ItemStack input, ItemStack output, int slotsBefore) {}

    private record Key(MaterialForm form, int count) {}

    private static final List<PieceRule> ALL = new ArrayList<>();
    /** Only rules for a single piece share a key. */
    private static final Map<Key, List<PieceRule>> BY_INPUT = new HashMap<>();

    static {
        split("oreRaw", "gem", 1);
        split("oreRaw", "rawOreChunk", 3);
        for (String crushed : List.of("crushed", "crushedPurified", "crushedCentrifuged")) {
            split(crushed, crushed + "Tiny", 9);
            split(crushed, "gemFlawed", 1);
        }
        split("ingot", "nugget", 9);
        split("ingot", "chunkGt", 4);
        split("billet", "nugget", 6);
        split("dust", "dustTiny", 9);
        split("dust", "dustSmall", 4);
        split("dustTiny", "dustDiv72", 8);
        split("dustSmall", "dustDiv72", 18);
        split("blockRaw", "oreRaw", 9);
        split("blockDust", "dust", 9);
        split("blockDust", "dustSmall", 36);
        split("blockIngot", "ingot", 9);
        split("blockIngot", "chunkGt", 36);
        split("blockGem", "gem", 9);
        split("blockPlate", "plate", 9);
        split("blockPlateGem", "plateGem", 9);

        join("rawOreChunk", 3, "oreRaw", 1);
        for (String crushed : List.of("crushed", "crushedPurified", "crushedCentrifuged")) join(crushed + "Tiny", 9, crushed, 1);
        // Billets weigh two thirds of an ingot, and what does not add up becomes nuggets.
        for (int ingots = 2; ingots <= 8; ingots += 2) join("ingot", ingots, "billet", ingots / 2 * 3);
        for (int ingots = 3; ingots <= 7; ingots += 2) join("ingot", ingots, "nugget", ingots * 9);
        join("ingot", 9, "blockIngot", 1);
        for (int billets = 2; billets <= 9; billets++) {
            if (billets % 3 == 0) join("billet", billets, "ingot", billets / 3 * 2);
            else join("billet", billets, "nugget", billets * 6);
        }
        join("chunkGt", 4, "ingot", 1);
        join("chunkGt", 8, "billet", 3);
        join("nugget", 6, "billet", 1);
        join("nugget", 9, "ingot", 1);
        join("dustDiv72", 8, "dustTiny", 1);
        join("dustTiny", 9, "dust", 1);
        join("dustSmall", 4, "dust", 1);
        join("dustSmall", 8, "dust", 2);
        join("oreRaw", 9, "blockRaw", 1);
        join("dust", 9, "blockDust", 1);
        join("gem", 9, "blockGem", 1);
        join("plate", 9, "blockPlate", 1);
        join("plateGem", 9, "blockPlateGem", 1);
        for (String plate : List.of("plateTiny", "plateGemTiny")) {
            join(plate, 5, "casingSmall", 1);
            join(plate, 9, "casingSmall", 2);
        }

        for (MaterialForm form : MaterialCatalog.get().forms()) {
            if (form.name().equals("oreRaw")) continue;
            if (form.hasTag(MaterialTags.STANDARD_ORE_FORM)) split(form.name(), "oreRaw", 1);
            if (form.hasTag(MaterialTags.DENSE_ORE_FORM)) split(form.name(), "oreRaw", 2);
        }
        for (int thick = 1; thick <= LARGEST_WIRE; thick++) {
            for (int thin = 1; thin < thick; thin++) {
                if (thick % thin != 0) continue;
                if (thick / thin <= GRID_SIZE) join(wire(thin), thick / thin, wire(thick), 1);
                split(wire(thick), wire(thin), thick / thin);
            }
        }
    }

    private PieceRules() {}

    public static List<PieceRule> all() {
        return List.copyOf(ALL);
    }

    /**
     * What some pieces of a material become.
     *
     * @param slotsBefore how many slots of the grid are empty before the first piece
     * @return an empty stack if there is no rule
     */
    static ItemStack resultFor(Content content, int count, int slotsBefore) {
        List<PieceRule> rules = BY_INPUT.getOrDefault(new Key(content.form(), count), List.of());
        return rules.isEmpty() ? ItemStack.EMPTY : rules.get(slotsBefore % rules.size()).resultFor(content.material());
    }

    /**
     * Every single recipe that follows from the rules, tens of thousands of them. The game only knows
     * {@link PieceRecipe}, so a recipe viewer has to be given these.
     */
    public static Stream<Example> examples() {
        return BuiltInRegistries.ITEM.stream().flatMap(item -> MaterialItemLookup.contentOf(new ItemStack(item)).stream()
                .flatMap(content -> ALL.stream().filter(rule -> rule.input().equals(content.form()))
                        .map(rule -> new Example(new ItemStack(item, rule.inputCount()), rule.resultFor(content.material()), rule.slotsBefore())))
                .filter(example -> !example.output().isEmpty()));
    }

    private static String wire(int size) {
        return "wireGt%02d".formatted(size);
    }

    private static void split(String input, String output, int count) {
        add(input, 1, output, count);
    }

    private static void join(String input, int count, String output, int outputCount) {
        add(input, count, output, outputCount);
    }

    private static void add(String input, int inputCount, String output, int outputCount) {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<PieceRule> sameInput = BY_INPUT.computeIfAbsent(new Key(catalog.form(input), inputCount), key -> new ArrayList<>());
        if (inputCount > 1 && !sameInput.isEmpty()) throw new IllegalStateException("Two rules for " + inputCount + " " + input);
        PieceRule rule = new PieceRule(catalog.form(input), inputCount, catalog.form(output), outputCount, sameInput.size());
        sameInput.add(rule);
        ALL.add(rule);
    }
}
