package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/**
 * One rule that turns forms of a material into other forms, such as "one crushed ore becomes one dust and some specks",
 * for every material that meets a condition.
 *
 * <p>Only the listed inputs may be present. The original expresses this with an "empty slot" item among the inputs.
 *
 * @param inputs          forms used up, all of the same material and in any order
 * @param outputs         forms that come out, and how likely
 * @param outputMaterial  whether the outputs keep the material of the inputs or are what it becomes when ground
 * @param energyPerTick   see {@link MachineRecipe}
 * @param duration        ticks it takes for a material, see {@link #forEveryUnit}
 */
public record FormRecipe(List<Portion> inputs, List<Product> outputs, OutputMaterial outputMaterial,
                         long energyPerTick, ToLongFunction<Material> duration, Predicate<Material> condition)
        implements RecipeSource {

    /** A number of pieces in one form. */
    public record Portion(MaterialForm form, int count) {
        public static Portion of(String form, int count) {
            return new Portion(MaterialCatalog.get().form(form), count);
        }

        /** This portion as an output that always comes out. */
        public Product certain() {
            return withChance(RecipeOutput.CERTAIN);
        }

        /** @param chance see {@link RecipeOutput} */
        public Product withChance(int chance) {
            return new Product(this, chance);
        }

        private long amount() {
            return form.amount() * count;
        }

        private ItemStack stackOf(Material material) {
            return MaterialItemLookup.stack(form.name(), material, count);
        }
    }

    /** A portion that comes out with some luck. */
    public record Product(Portion portion, int chance) {}

    public enum OutputMaterial { SAME, GROUND }

    public FormRecipe {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
    }

    /** @param durationPerUnit see {@link #forEveryUnit} */
    public FormRecipe(List<Portion> inputs, List<Product> outputs, OutputMaterial outputMaterial,
                      long energyPerTick, long durationPerUnit, Predicate<Material> condition) {
        this(inputs, outputs, outputMaterial, energyPerTick, forEveryUnit(durationPerUnit, inputs, outputs), condition);
    }

    /** So many ticks for one unit of a material with tool quality 0. Each quality level adds as much again. */
    private static ToLongFunction<Material> forEveryUnit(long ticks, List<Portion> inputs, List<Product> outputs) {
        long amount = Math.max(totalAmount(inputs), totalAmount(outputs.stream().map(Product::portion).toList()));
        return material -> Math.max(1, MaterialUnits.convert(
                amount, MaterialUnits.UNIT, ticks * (1 + material.toolQuality()), Rounding.UP));
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> slots) {
        List<ItemStack> available = new ArrayList<>(slots.stream().filter(stack -> !stack.isEmpty()).toList());
        if (available.size() != inputs.size()) return Optional.empty();

        Optional<Material> material = MaterialItemLookup.contentOf(available.getFirst()).map(Content::material);
        if (material.isEmpty()) return Optional.empty();

        List<ItemStack> used = new ArrayList<>();
        for (Portion input : inputs) {
            Optional<ItemStack> match = available.stream().filter(stack -> matches(stack, input, material.get())).findFirst();
            if (match.isEmpty()) return Optional.empty();
            available.remove(match.get());
            used.add(match.get().copyWithCount(input.count));
        }
        return outputsFor(material.get())
                .map(results -> new MachineRecipe(used, results, List.of(), energyPerTick, duration.applyAsLong(material.get())));
    }

    /** The recipe for every material that has it. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return MaterialCatalog.get().materials().stream().flatMap(material -> outputsFor(material).map(results -> new MachineRecipe(
                inputs.stream().map(input -> input.stackOf(material)).toList(), results, List.of(), energyPerTick,
                duration.applyAsLong(material))).stream());
    }

    /** Whether the item is one of the inputs of a recipe that exists, no matter how many there are. */
    public boolean accepts(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack)
                .filter(content -> inputs.stream().anyMatch(input -> input.form.equals(content.form())))
                .flatMap(content -> outputsFor(content.material()))
                .isPresent();
    }

    private static boolean matches(ItemStack stack, Portion input, Material material) {
        return stack.getCount() >= input.count
                && MaterialItemLookup.contentOf(stack).equals(Optional.of(new Content(input.form, material)));
    }

    /** The results, or empty if there is no recipe for the material. A recipe needs all of its items to exist. */
    private Optional<List<RecipeOutput>> outputsFor(Material material) {
        if (material.hasTag(MaterialTags.INVALID) || !condition.test(material)) return Optional.empty();
        if (inputs.stream().anyMatch(input -> input.stackOf(material).isEmpty())) return Optional.empty();

        Material result = switch (outputMaterial) {
            case SAME -> material;
            case GROUND -> MaterialCatalog.get().material(material.resultOf(ProcessingStep.PULVERIZING).material());
        };
        List<RecipeOutput> results = new ArrayList<>();
        for (Product output : outputs) {
            ItemStack stack = output.portion.stackOf(result);
            if (stack.isEmpty()) return Optional.empty();
            results.add(new RecipeOutput(stack, output.chance));
        }
        return Optional.of(results);
    }

    private static long totalAmount(List<Portion> portions) {
        return portions.stream().mapToLong(Portion::amount).sum();
    }
}
