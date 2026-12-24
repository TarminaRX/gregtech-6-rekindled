package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialAmount;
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

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static gregtech.material.MaterialUnits.UNIT;

/**
 * Crushes any ore with a hammer blow. Mining with a hard hammer uses it too.
 *
 * <p>Stone around the ore makes the work take longer but gives nothing, because a hammer has only one output slot.
 */
public final class OreCrushing implements RecipeSource {
    /** The original leaves out bedrock ore on purpose and never finished the other three. */
    private static final Set<String> UNSUPPORTED_FORMS = Set.of("oreBedrock", "oreSmall", "oreRich", "oreNormal");
    private static final long ENERGY_PER_TICK = 16;

    /** The original's fixed recipes for stone, glass and other blocks are not here yet. */
    public static final RecipeMap HAMMER = new RecipeMap("hammer", 1, 1, List.of(new OreCrushing()));

    private OreCrushing() {}

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        ItemStack ore = inputs.getFirst();
        return MaterialItemLookup.contentOf(ore)
                .filter(OreCrushing::isCrushable)
                .flatMap(content -> crush(ore, content));
    }

    private static boolean isCrushable(Content content) {
        MaterialForm form = content.form();
        return form.hasTag(MaterialTags.ORE_FORM)
                && !form.hasTag(MaterialTags.DUST_ORE_FORM)
                && !form.hasTag(MaterialTags.CONTAINER_FORM)
                && !UNSUPPORTED_FORMS.contains(form.name())
                && !content.material().hasTag(MaterialTags.ANTIMATTER);
    }

    private static Optional<MachineRecipe> crush(ItemStack ore, Content content) {
        Material material = content.material();
        boolean poor = content.form().name().equals("orePoor");
        int pieces = material.oreMultiplier() * material.oreProcessingMultiplier() * richness(content.form());

        ItemStack output = poor
                ? crushedOrDust("crushedTiny", "dustTiny", material, 2 * pieces)
                : crushedOrDust("crushed", "dust", material, pieces);
        if (output.isEmpty()) return Optional.empty();

        long duration = (poor ? 16L : 32L) * output.getCount() * (material.toolQuality() + 1);
        if (!poor) duration += content.form().byproducts().stream().mapToLong(OreCrushing::durationForStone).sum();
        return Optional.of(new MachineRecipe(
                List.of(ore.copyWithCount(1)), List.of(output), ENERGY_PER_TICK, Math.max(1, duration)));
    }

    private static int richness(MaterialForm form) {
        if (form.name().equals("blockRaw")) return 9;
        return form.hasTag(MaterialTags.DENSE_ORE_FORM) ? 2 : 1;
    }

    /** Crushing can change the material: iron ore becomes crushed hematite. */
    private static ItemStack crushedOrDust(String crushedForm, String dustForm, Material ore, int pieces) {
        MaterialAmount result = ore.resultOf(ProcessingStep.CRUSHING);
        Material material = MaterialCatalog.get().material(result.material());
        int count = (int) MaterialUnits.convert(result.amount(), UNIT, pieces, Rounding.DOWN);
        ItemStack crushed = MaterialItemLookup.stack(crushedForm, material, count);
        return crushed.isEmpty() ? MaterialItemLookup.stack(dustForm, material, count) : crushed;
    }

    private static long durationForStone(MaterialAmount stone) {
        int quality = MaterialCatalog.get().material(stone.material()).toolQuality();
        return MaterialUnits.convert(stone.amount(), UNIT, 64L * (quality + 1), Rounding.UP);
    }
}
