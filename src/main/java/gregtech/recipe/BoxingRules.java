package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Rules for packing and unpacking pieces of any material, by the form that goes in. */
final class BoxingRules implements RecipeSource {
    private static final String EXPLODES_IN_MACHINES = "PROPERTIES.EXPLODES_IN_NONVANILLA_CRAFTING_GRID";
    private static final String EMPTY = "Empty";
    private static final long ENERGY_PER_TICK = 16;

    /**
     * @param with what else goes in, if anything. It is looked up late, because there are no items at first
     * @param rest what else comes out, if anything
     */
    private record Rule(Portion input, Portion output, Optional<Extra> with, Optional<Extra> rest, long duration, Predicate<Material> condition) {}

    /** An item next to the pieces. As long as it does not exist, neither do the recipes with it. */
    private record Extra(Supplier<ItemStack> item, boolean isKept) {
        /** A number that tells recipes apart. It stays in the machine. */
        static Extra tag(int number) {
            return new Extra(() -> GTSelectorTags.all().get(number).toStack(), true);
        }

        /** @param planks old name of the blocks of which the crate is one */
        static Extra crate(String planks, int count) {
            return new Extra(() -> OldItems.find(planks, CRATE_META).stream().findFirst().map(crate -> new ItemStack(crate, count)).orElse(ItemStack.EMPTY), false);
        }

        /** What is left of an arrow, for example. */
        static Extra empty(String form) {
            return new Extra(() -> MaterialItemLookup.stack(form, MaterialCatalog.get().material(EMPTY), 1), false);
        }
    }

    private static final int CRATE_META = 11;
    private static final String CRATES = "gregtech:gt.block.planks";
    private static final String FIREPROOF_CRATES = "gregtech:gt.block.planks.fireproof";
    /** What is packed in crates and blocks, by the form of a piece. */
    private static final Map<String, String> PACKED = Map.of(
            "oreRaw", "Raw", "dust", "Dust", "gem", "Gem", "ingot", "Ingot", "plate", "Plate", "plateGem", "PlateGem");
    private static final List<String> CRUSHED = List.of("crushed", "crushedPurified", "crushedCentrifuged");
    private static final int THICKEST_WIRE = 16;

    private final Map<MaterialForm, List<Rule>> byForm = new HashMap<>();

    private BoxingRules() {}

    static BoxingRules packing() {
        BoxingRules rules = new BoxingRules();
        rules.pack("pipeMedium", 4, "pipeQuadruple", 1, 4, true);
        rules.pack("pipeSmall", 9, "pipeNonuple", 1, 9, true);
        for (String crates : List.of(CRATES, FIREPROOF_CRATES)) {
            rules.crate("dustSmall", 64, "crateGtDust", 1, crates);
            rules.crate("chunkGt", 64, "crateGtIngot", 1, crates);
            rules.crate("billet", 24, "crateGtIngot", 1, crates);
            PACKED.forEach((piece, packed) -> {
                rules.crate(piece, 64, "crateGt64" + packed, 1, crates);
                rules.crate("block" + packed, 64, "crateGt64" + packed, 9, crates);
            });
        }
        PACKED.forEach((piece, packed) -> rules.pack(piece, 9, "block" + packed, 1, 9, false));
        rules.pack("dustSmall", 36, "blockDust", 1, 9, false);
        rules.pack("chunkGt", 36, "blockIngot", 1, 9, false);
        rules.pack("billet", 27, "blockIngot", 2, 9, false);
        CRUSHED.forEach(crushed -> rules.pack(crushed + "Tiny", 9, crushed, 1, 9, false));
        rules.pack("dustDiv72", 8, "dustTiny", 1, 9, false);
        rules.pack("dustDiv72", 18, "dustSmall", 1, 4, false);
        rules.pack("dustTiny", 9, "dust", 1, 9, false);
        rules.pack("dustSmall", 4, "dust", 1, 4, false);
        rules.pack("nugget", 6, "billet", 1, 6, false);
        rules.pack("ingot", 2, "billet", 3, 6, false);
        rules.pack("nugget", 9, "ingot", 1, 9, false);
        rules.pack("chunkGt", 4, "ingot", 1, 4, false);
        rules.pack("billet", 3, "ingot", 2, 3, false);
        rules.pack("plateTiny", 9, "casingSmall", 2, 9, false);
        rules.pack("plateGemTiny", 9, "casingSmall", 2, 9, false);
        return rules;
    }

    static BoxingRules unpacking() {
        BoxingRules rules = new BoxingRules();
        rules.takeApart("toolHeadPickaxeGem", "gemFlawed", 2);
        rules.takeApart("arrowGtWood", "toolHeadArrow", 1);
        rules.takeApart("arrowGtPlastic", "toolHeadArrow", 1);
        rules.takeApart("bulletGtSmall", "dustTiny", 1);
        rules.takeApart("bulletGtMedium", "dustTiny", 2);
        rules.takeApart("bulletGtLarge", "dustTiny", 3);
        rules.unpack("pipeQuadruple", "pipeMedium", 4, Optional.empty(), true);
        rules.unpack("pipeNonuple", "pipeSmall", 9, Optional.empty(), true);
        PACKED.forEach((piece, packed) -> {
            Optional<Extra> crate = Optional.of(Extra.crate(CRATES, 1));
            rules.unpack("crateGt" + packed, piece, 16, crate, true);
            rules.unpack("crateGt64" + packed, piece, 64, crate, true);
            rules.unpack("block" + packed, piece, 9, Optional.empty(), false);
        });
        CRUSHED.forEach(crushed -> rules.unpack(crushed, crushed + "Tiny", 9, Optional.empty(), false));
        rules.unpack("ingot", "nugget", 9, Optional.empty(), false);
        rules.unpack("billet", "nugget", 6, Optional.empty(), false);
        rules.unpack("dust", "dustTiny", 9, Optional.empty(), false);
        rules.unpack("dustSmall", "dustDiv72", 18, Optional.empty(), false);
        rules.unpack("dustTiny", "dustDiv72", 8, Optional.empty(), false);
        // The original also lists the wires in between, but always finds the thinnest one first.
        for (int size = 2; size <= THICKEST_WIRE; size++) rules.unpack("wireGt%02d".formatted(size), "wireGt01", size, Optional.empty(), true);
        return rules;
    }

    private void pack(String input, int count, String output, int outputCount, int tag, boolean evenIfExplosive) {
        add(input, count, output, outputCount, Optional.of(Extra.tag(tag)), Optional.empty(), 16, evenIfExplosive ? material -> true : BoxingRules::isSafe);
    }

    private void crate(String input, int count, String output, int crates, String kind) {
        add(input, count, output, crates, Optional.of(Extra.crate(kind, crates)), Optional.empty(), 16L * crates, material -> true);
    }

    private void unpack(String input, String output, int count, Optional<Extra> rest, boolean evenIfExplosive) {
        add(input, 1, output, count, Optional.empty(), rest, 16, evenIfExplosive ? material -> true : BoxingRules::isSafe);
    }

    private void takeApart(String input, String output, int count) {
        add(input, 1, output, count, Optional.empty(), Optional.of(Extra.empty(input)), 16, material -> !material.name().equals(EMPTY));
    }

    private void add(String input, int count, String output, int outputCount, Optional<Extra> with, Optional<Extra> rest, long duration, Predicate<Material> condition) {
        Rule rule = new Rule(Portion.of(input, count), Portion.of(output, outputCount), with, rest, duration, condition);
        byForm.computeIfAbsent(rule.input.form(), form -> new ArrayList<>()).add(rule);
    }

    private static boolean isSafe(Material material) {
        return !material.hasTag(EXPLODES_IN_MACHINES);
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return findAll(level, new MachineInputs(inputs, List.of())).stream().findFirst();
    }

    @Override
    public List<MachineRecipe> findAll(Level level, MachineInputs inputs) {
        return inputs.items().stream().flatMap(this::recipesWith).filter(inputs::areEnoughFor).toList();
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.allItems().flatMap(this::recipesWith);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return recipesWith(input).findAny().isPresent() || byForm.values().stream().flatMap(List::stream).flatMap(rule -> rule.with.stream())
                .distinct().anyMatch(extra -> input.is(extra.item.get().getItem()) && !input.isEmpty());
    }

    private Stream<MachineRecipe> recipesWith(ItemStack pieces) {
        return MaterialItemLookup.contentsOf(pieces).stream().flatMap(content -> byForm.getOrDefault(content.form(), List.of()).stream()
                .map(rule -> apply(rule, pieces, content.material())).filter(Objects::nonNull));
    }

    /** Null if the material does not have it, or if an item is missing. */
    private static MachineRecipe apply(Rule rule, ItemStack pieces, Material material) {
        if (material.hasTag(MaterialTags.ANTIMATTER) || material.hasTag(MaterialTags.INVALID) || !rule.condition.test(material)) return null;
        List<RecipeInput> inputs = new ArrayList<>(List.of(RecipeInput.used(pieces.copyWithCount(rule.input.count()))));
        List<RecipeOutput> outputs = new ArrayList<>();
        ItemStack output = MaterialItemLookup.stack(rule.output.form().name(), material, rule.output.count());
        if (output.isEmpty()) return null;
        outputs.add(RecipeOutput.certain(output));
        if (rule.with.isPresent()) {
            ItemStack with = rule.with.get().item.get();
            if (with.isEmpty()) return null;
            inputs.add(new RecipeInput(with, rule.with.get().isKept));
        }
        if (rule.rest.isPresent()) {
            ItemStack rest = rule.rest.get().item.get();
            if (rest.isEmpty()) return null;
            outputs.add(RecipeOutput.certain(rest));
        }
        return new MachineRecipe(inputs, outputs, List.of(), List.of(), ENERGY_PER_TICK, rule.duration);
    }
}
