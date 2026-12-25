package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.recipe.FormRecipe.OutputMaterial;
import gregtech.recipe.FormRecipe.Portion;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static gregtech.recipe.FormingRules.EASY_DURATION;
import static gregtech.recipe.FormingRules.ENERGY_PER_TICK;
import net.minecraft.world.level.Level;

/**
 * Joins pieces of one material. If the same pieces could become several things, the number on a selector tag decides.
 *
 * <p>Pieces lie next to tags and to each other, so one set of them can fit several rules. {@link ClashingRecipes} chooses.
 */
final class Welding implements CandidateSource {
    private static final int NO_TAG = 0;
    private static final long HARD_DURATION_PER_UNIT = 64;
    /** Unlike for the machines that bend and roll, it does not help if something is soft. */
    private static final Predicate<Material> EASY = material -> material.hasTag(MaterialTags.FURNACE);
    private static final Predicate<Material> WELDABLE = FormingRules.SMITHABLE.and(material -> !material.hasTag(MaterialTags.FLAMMABLE));
    private static final Predicate<Material> UNCOATED = WELDABLE.and(FormingRules.SOLID);

    /** @param tag number of the selector tag, or {@link #NO_TAG} */
    private record Rule(FormRecipe recipe, int tag) {
        /** The recipe for one material, or empty if there is none or not some of everything in the machine. */
        Optional<MachineRecipe> forMaterial(Material material, List<ItemStack> present) {
            if (tag != NO_TAG && present.stream().noneMatch(this::isTag)) return Optional.empty();
            List<ItemStack> pieces = new ArrayList<>();
            for (Portion input : recipe.inputs()) {
                Content content = new Content(input.form(), material);
                // There may not be enough yet, but the recipe has to say how much it needs.
                Optional<ItemStack> piece = present.stream()
                        .filter(stack -> MaterialItemLookup.contentOf(stack).filter(content::equals).isPresent()).findFirst();
                if (piece.isEmpty()) return Optional.empty();
                pieces.add(piece.get().copyWithCount(input.count()));
            }
            return recipe.find(null, pieces).map(found -> tag == NO_TAG ? found : withTag(found));
        }

        boolean isTag(ItemStack stack) {
            return tag != NO_TAG && stack.is(GTSelectorTags.all().get(tag).get());
        }

        private MachineRecipe withTag(MachineRecipe found) {
            RecipeInput selector = RecipeInput.kept(GTSelectorTags.all().get(tag).toStack());
            return new MachineRecipe(Stream.concat(found.inputs().stream(), Stream.of(selector)).toList(), found.outputs(),
                    found.fluidInputs(), found.fluidOutputs(), found.energyPerTick(), found.duration());
        }
    }

    private final List<Rule> rules = new ArrayList<>();
    private final Map<MaterialForm, List<Rule>> byForm = new HashMap<>();

    Welding() {
        join("ingot", 2, "ingotDouble", 1, 2, EASY_DURATION * 2, UNCOATED);
        join("ingot", 3, "ingotTriple", 1, 3, EASY_DURATION * 3, UNCOATED);
        join("ingot", 4, "ingotQuadruple", 1, 4, EASY_DURATION * 4, UNCOATED);
        join("ingot", 5, "ingotQuintuple", 1, 5, EASY_DURATION * 5, UNCOATED);
        join("ingot", 9, "blockSolid", 1, 9, EASY_DURATION * 9, UNCOATED);
        join("plateCurved", 1, "pipeTiny", 2, 1, EASY_DURATION, UNCOATED);
        join("plateCurved", 1, "pipeSmall", 1, 2, EASY_DURATION, UNCOATED);
        join("plateCurved", 3, "pipeMedium", 1, 3, EASY_DURATION * 3, UNCOATED);
        join("plateCurved", 6, "pipeLarge", 1, 4, EASY_DURATION * 6, UNCOATED);
        join("plateCurved", 12, "pipeHuge", 1, 5, EASY_DURATION * 12, UNCOATED);
        join("casingSmall", 2, "plate", 1, 2, EASY_DURATION, UNCOATED);
        join("bolt", 4, "stick", 1, 4, EASY_DURATION / 2, WELDABLE);
        join("bolt", 8, "stickLong", 1, 8, EASY_DURATION, WELDABLE);
        join("stick", 2, "stickLong", 1, 2, EASY_DURATION, WELDABLE);

        add(List.of(Portion.of("plateCurved", 4), Portion.of("ring", 1)), Portion.of("rotor", 1), NO_TAG, EASY_DURATION * 4, WELDABLE);
        casing("plate", "casingMachine", EASY_DURATION * 8);
        casing("plateDouble", "casingMachineDouble", EASY_DURATION * 14);
        casing("plateQuadruple", "casingMachineQuadruple", EASY_DURATION * 26);
        casing("plateDense", "casingMachineDense", EASY_DURATION * 56);
        for (Rule rule : rules) {
            for (Portion input : rule.recipe.inputs()) byForm.computeIfAbsent(input.form(), form -> new ArrayList<>()).add(rule);
        }
    }

    private void join(String input, int count, String output, int outputCount, int tag, long easyDuration, Predicate<Material> condition) {
        add(List.of(Portion.of(input, count)), Portion.of(output, outputCount), tag, easyDuration, condition);
    }

    /** Six sides and a frame of rods. */
    private void casing(String plate, String casing, long easyDuration) {
        for (Portion rods : List.of(Portion.of("stickLong", 2), Portion.of("stick", 4))) {
            add(List.of(Portion.of(plate, 6), rods), Portion.of(casing, 1), NO_TAG, easyDuration, WELDABLE);
        }
    }

    private void add(List<Portion> inputs, Portion output, int tag, long easyDuration, Predicate<Material> condition) {
        rules.add(new Rule(new FormRecipe(inputs, List.of(output.certain()), OutputMaterial.SAME,
                ENERGY_PER_TICK, HARD_DURATION_PER_UNIT, condition.and(EASY.negate())), tag));
        rules.add(new Rule(new FormRecipe(inputs, List.of(output.certain()), OutputMaterial.SAME,
                ENERGY_PER_TICK, material -> easyDuration, condition.and(EASY)), tag));
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<MachineRecipe> candidates = new ArrayList<>();
        inputs.items().stream().flatMap(stack -> MaterialItemLookup.contentOf(stack).stream()).distinct().forEach(content -> {
            for (Rule rule : byForm.getOrDefault(content.form(), List.of())) {
                // A rule with two forms would come up for each of them.
                if (rule.recipe.inputs().getFirst().form().equals(content.form())) {
                    rule.forMaterial(content.material(), inputs.items()).ifPresent(candidates::add);
                }
            }
        });
        return candidates;
    }

    @Override
    public boolean accepts(ItemStack input) {
        return rules.stream().anyMatch(rule -> rule.isTag(input)) || MaterialItemLookup.contentOf(input).stream()
                .flatMap(content -> byForm.getOrDefault(content.form(), List.of()).stream()).anyMatch(rule -> rule.recipe.accepts(input));
    }

    @Override
    public boolean accepts(FluidStack input) {
        return false;
    }

    /** Every form of a material at once, and every selector tag. Amounts do not matter for candidates. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        List<ItemStack> tags = RecipeExamples.selectorTags();
        return RecipeExamples.itemsByMaterial().values().stream().flatMap(pieces -> candidates(
                new MachineInputs(Stream.concat(pieces.stream(), tags.stream()).toList(), List.of())).stream());
    }
}
