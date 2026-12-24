package gregtech.recipe;

import gregtech.fluid.FluidContainers;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Tears any item apart whose materials are known, such as tools, armour, machines and pipes. In the original this is a
 * class of its own, and its recipes are in no list. That is why the export does not have them.
 */
final class ItemShredding implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final int OUTPUT_SLOTS = 12;
    private static final long QUARTZ_DURATION = 64;
    private static final long SOFT_DURATION = 2;
    private static final long USUAL_DURATION = 256;
    private static final List<String> SOFT = List.of(MaterialTags.BRITTLE, MaterialTags.STRETCHY, MaterialTags.BOUNCY,
            MaterialTags.STONE, MaterialTags.WOOD, MaterialTags.FOOD, MaterialTags.MEAT, MaterialTags.ROTTEN);

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack input = inputs.getFirst();
        if (input.isEmpty() || !isSuitable(input)) return Optional.empty();
        List<MaterialAmount> contents = ItemContents.of(input).orElse(List.of());
        if (contents.isEmpty() || materialOf(contents.getFirst()).hasTag(MaterialTags.ANTIMATTER)) return Optional.empty();

        List<ItemStack> dusts = new ArrayList<>();
        long duration = 0;
        for (Map.Entry<String, Long> part : groundParts(contents).entrySet()) {
            Material material = MaterialCatalog.get().material(part.getKey());
            duration += duration(material, part.getValue());
            ItemStack dust = DustAmounts.dust(material, part.getValue());
            if (!dust.isEmpty() && dusts.size() < OUTPUT_SLOTS) dusts.add(dust);
        }
        if (dusts.isEmpty()) return Optional.empty();
        return Optional.of(new MachineRecipe(List.of(input.copyWithCount(1)), dusts, ENERGY_PER_TICK, Math.max(1, duration)));
    }

    /** Containers have to be empty. */
    private static boolean isSuitable(ItemStack input) {
        return ItemContents.formOf(input).filter(content -> !content.form().hasTag(MaterialTags.RECYCLABLE_FORM)
                || isUnsuitable(content.form())).isEmpty() && FluidContainers.contentsOf(input).isEmpty();
    }

    /** Dust cannot get any finer, and ore has machines of its own. */
    static boolean isUnsuitable(MaterialForm form) {
        return form.hasTag(MaterialTags.DUST_BASED_FORM) || form.hasTag(MaterialTags.ORE_FORM)
                || form.hasTag(MaterialTags.ORE_PROCESSING_FORM) || form.hasTag(MaterialTags.CONTAINER_FORM);
    }

    /** Several materials can become the same dust. */
    private static Map<String, Long> groundParts(List<MaterialAmount> contents) {
        Map<String, Long> parts = new LinkedHashMap<>();
        for (MaterialAmount part : contents) {
            MaterialAmount ground = materialOf(part).resultOf(ProcessingStep.PULVERIZING);
            long amount = MaterialUnits.convert(part.amount(), MaterialUnits.UNIT, ground.amount(), Rounding.DOWN);
            if (amount > 0) parts.merge(ground.material(), amount, Long::sum);
        }
        return parts;
    }

    private static Material materialOf(MaterialAmount part) {
        return MaterialCatalog.get().material(part.material());
    }

    private static long duration(Material material, long amount) {
        long perUnit = material.hasTag(MaterialTags.QUARTZ) ? QUARTZ_DURATION
                : SOFT.stream().anyMatch(material::hasTag) ? SOFT_DURATION : USUAL_DURATION;
        return MaterialUnits.convert(amount, MaterialUnits.UNIT, perUnit * Math.max(1, material.toolQuality() + 1), Rounding.UP);
    }
}
