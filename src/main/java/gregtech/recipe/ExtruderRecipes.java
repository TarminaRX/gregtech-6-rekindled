package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.recipe.ExtruderShape.Heat;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTExtruderShapes;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Presses nearly any form of a material into the form of an extruder shape.
 *
 * <p>Materials that get soft easily are quick and work with both kinds of shapes. All others take more energy than the
 * smallest extruder has, and the shapes for high heat.
 */
public final class ExtruderRecipes implements RecipeSource {
    private static final int LARGEST_STACK = 64;
    private static final long EASY_ENERGY_PER_TICK = 16;
    private static final long EASY_DURATION_PER_UNIT = 64;
    private static final long HARD_ENERGY_PER_TICK = 96;
    private static final long SHORTEST_HARD_DURATION = 16;
    private static final long HEAT_PER_ENERGY = 75;
    private static final long ROOM_TEMPERATURE = 293;

    /** What a shape in the machine does. */
    private record Press(MaterialForm form, Heat heat) {
        boolean takes(MaterialForm input) {
            return !input.equals(form) && (input.hasTag(MaterialTags.EXTRUDABLE_FORM) || input.hasTag(MaterialTags.INGOT_BASED_FORM)
                    || input.hasTag(MaterialTags.GEM_BASED_FORM) || heat == Heat.LOW && input.hasTag(MaterialTags.DUST_BASED_FORM));
        }

        boolean takes(Material material) {
            if (!isExtrudable(material) || heat == Heat.LOW && !isEasy(material)) return false;
            // Metals become foil and fine wire in other machines.
            boolean isOnlyForUnsmithable = form.name().equals("foil") || form.name().equals("wireFine");
            return !isOnlyForUnsmithable || !material.hasTag(MaterialTags.SMITHABLE);
        }
    }

    /** What is not a material in some form, such as glass bottles, and the rocks. The original asks these first. */
    public static final RecipeMap EXTRUDER = RecipeMap.of("gt.recipe.extruder",
            List.of(ExportedRecipes.of("gt.recipe.extruder"), new ExtruderRecipes()));

    /** Filled when it is first needed, because it takes registered items. */
    private volatile Map<Item, Press> presses;

    private ExtruderRecipes() {}

    private Map<Item, Press> presses() {
        if (presses == null) {
            Map<Item, Press> found = new HashMap<>();
            GTExtruderShapes.all().forEach((heat, shapes) -> shapes.forEach((shape, item) -> shape.form().ifPresent(
                    form -> found.put(item.get(), new Press(MaterialCatalog.get().form(form), heat)))));
            presses = Map.copyOf(found);
        }
        return presses;
    }

    @Override
    public void prepare() {
        presses();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        for (ItemStack shape : inputs) {
            Press press = presses().get(shape.getItem());
            if (press == null) continue;
            for (ItemStack input : inputs) {
                if (input.isEmpty() || input == shape) continue;
                Optional<MachineRecipe> recipe = MaterialItemLookup.contentOf(input)
                        .flatMap(content -> press(input, content, shape, press));
                if (recipe.isPresent()) return recipe;
            }
        }
        return Optional.empty();
    }

    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return RecipeExamples.pairedWith(this, level, presses().keySet().stream().map(ItemStack::new).toList());
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return presses().containsKey(input.getItem()) || MaterialItemLookup.contentOf(input)
                .filter(content -> isExtrudable(content.material()))
                .filter(content -> presses().values().stream().anyMatch(press ->
                        press.takes(content.form()) && press.takes(content.material())))
                .isPresent();
    }

    private static Optional<MachineRecipe> press(ItemStack input, Content content, ItemStack shape, Press press) {
        MaterialForm from = content.form();
        MaterialForm to = press.form();
        Material material = content.material();
        if (from.amount() <= 0 || !press.takes(from) || !press.takes(material)) return Optional.empty();

        long needed = to.amount() > from.amount() ? Math.ceilDiv(to.amount(), from.amount()) : 1;
        long made = to.amount() > from.amount() ? 1 : from.amount() / to.amount();
        if (needed > LARGEST_STACK || input.getCount() < needed) return Optional.empty();

        Material result = MaterialCatalog.get().material(material.resultOf(ProcessingStep.FORGING).material());
        List<RecipeOutput> outputs = new ArrayList<>();
        for (long rest = made; rest > 0 && outputs.size() < 2; rest -= LARGEST_STACK) {
            ItemStack output = MaterialItemLookup.stack(to.name(), result, (int) Math.min(LARGEST_STACK, rest));
            if (output.isEmpty()) return Optional.empty();
            outputs.add(RecipeOutput.certain(output));
        }
        boolean isEasy = isEasy(material);
        long duration = isEasy
                ? MaterialUnits.convert(to.amount() * made, MaterialUnits.UNIT, EASY_DURATION_PER_UNIT, Rounding.UP)
                : hardDuration(material, from.amount() * needed, result);
        return Optional.of(new MachineRecipe(
                List.of(RecipeInput.used(input.copyWithCount((int) needed)), RecipeInput.kept(shape)), outputs,
                List.of(), List.of(), isEasy ? EASY_ENERGY_PER_TICK : HARD_ENERGY_PER_TICK, duration));
    }

    /** Heating the material until it melts decides how long it takes. */
    private static long hardDuration(Material material, long amount, Material result) {
        double heat = (result.meltingPoint() - ROOM_TEMPERATURE) * material.weightOf(amount);
        return Math.max(SHORTEST_HARD_DURATION, 1 + (long) Math.abs(heat / (HEAT_PER_ENERGY * HARD_ENERGY_PER_TICK)));
    }

    private static boolean isEasy(Material material) {
        return material.hasTag(MaterialTags.EXTRUDABLE_EASILY);
    }

    private static boolean isExtrudable(Material material) {
        MaterialAmount forged = material.resultOf(ProcessingStep.FORGING);
        return material.hasTag(MaterialTags.EXTRUDABLE) && forged.amount() >= MaterialUnits.UNIT
                && !material.hasTag(MaterialTags.ANTIMATTER) && !material.hasTag(MaterialTags.INVALID);
    }
}
