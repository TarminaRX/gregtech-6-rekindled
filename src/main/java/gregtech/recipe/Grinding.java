package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Grinds one piece of a material into the dust it contains.
 *
 * <p>How well a material can be ground depends on the form it is in: anybody can crush a nugget, but not every ingot.
 */
final class Grinding implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;

    private final Map<MaterialForm, Predicate<Material>> conditions;
    private final long durationPerUnit;

    private Grinding(Map<MaterialForm, Predicate<Material>> conditions, long durationPerUnit) {
        this.conditions = Map.copyOf(conditions);
        this.durationPerUnit = durationPerUnit;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        return MaterialItemLookup.contentOf(input)
                .filter(content -> canGrind(content.form(), content.material()))
                .flatMap(content -> grind(input, content.form(), content.material()));
    }

    private boolean canGrind(MaterialForm form, Material material) {
        Predicate<Material> condition = conditions.get(form);
        return condition != null && condition.test(material)
                && !material.hasTag(MaterialTags.ANTIMATTER) && !material.hasTag(MaterialTags.INVALID);
    }

    private Optional<MachineRecipe> grind(ItemStack input, MaterialForm form, Material material) {
        ItemStack dust = DustAmounts.pulverize(material, form.amount());
        if (dust.isEmpty()) return Optional.empty();
        long duration = MaterialUnits.convert(
                form.amount(), MaterialUnits.UNIT, durationPerUnit * (1 + material.toolQuality()), Rounding.UP);
        return Optional.of(new MachineRecipe(
                List.of(input.copyWithCount(1)), List.of(dust), ENERGY_PER_TICK, Math.max(1, duration)));
    }

    /** Collects forms, and complains about those that do not exist or come up twice. */
    static final class Builder {
        private final Map<MaterialForm, Predicate<Material>> conditions = new HashMap<>();
        private final long durationPerUnit;

        /** @param durationPerUnit ticks for one unit of a material with tool quality 0; each level adds as much again */
        Builder(long durationPerUnit) {
            this.durationPerUnit = durationPerUnit;
        }

        /** Lets some materials be ground in the given forms. */
        Builder add(Predicate<Material> condition, String... forms) {
            for (String form : forms) {
                if (conditions.put(MaterialCatalog.get().form(form), condition) != null) {
                    throw new IllegalArgumentException("Two conditions for " + form);
                }
            }
            return this;
        }

        Grinding build() {
            return new Grinding(conditions, durationPerUnit);
        }
    }
}
