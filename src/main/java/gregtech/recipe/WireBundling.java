package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.world.level.Level;

/**
 * Weaves wires of one size into a thicker one. The number on the selector tag is the thickness of the result.
 */
final class WireBundling implements CandidateSource {
    private static final String WIRE = "wireGt";
    private static final int THICKEST = 16;
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION_PER_UNIT = 64;

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        return inputs.items().stream().flatMap(tag -> thicknessOn(tag).stream()).distinct().flatMap(thickness ->
                inputs.items().stream().flatMap(wire -> bundle(wire, thickness).stream())).toList();
    }

    private static Optional<Integer> thicknessOn(ItemStack tag) {
        for (int thickness = 2; thickness <= THICKEST; thickness++) {
            if (tag.is(GTSelectorTags.all().get(thickness).get())) return Optional.of(thickness);
        }
        return Optional.empty();
    }

    private static Optional<MachineRecipe> bundle(ItemStack wire, int thickness) {
        Optional<Content> content = MaterialItemLookup.contentOf(wire).filter(WireBundling::isWire);
        if (content.isEmpty()) return Optional.empty();
        Material material = content.get().material();
        int single = thicknessOf(content.get().form());
        if (single >= thickness || thickness % single != 0) return Optional.empty();
        ItemStack bundle = MaterialItemLookup.stack(WIRE + "%02d".formatted(thickness), material, 1);
        if (bundle.isEmpty()) return Optional.empty();

        long amount = MaterialCatalog.get().form(WIRE + "%02d".formatted(thickness)).amount();
        long duration = MaterialUnits.convert(amount, MaterialUnits.UNIT, DURATION_PER_UNIT * (1 + material.toolQuality()), Rounding.UP);
        return Optional.of(new MachineRecipe(
                List.of(RecipeInput.used(wire.copyWithCount(thickness / single)),
                        RecipeInput.kept(GTSelectorTags.all().get(thickness).toStack())),
                List.of(RecipeOutput.certain(bundle)), List.of(), List.of(), ENERGY_PER_TICK, Math.max(1, duration)));
    }

    private static boolean isWire(Content content) {
        return content.form().name().startsWith(WIRE) && !content.material().hasTag(MaterialTags.ANTIMATTER)
                && !content.material().hasTag(MaterialTags.INVALID);
    }

    private static int thicknessOf(MaterialForm wire) {
        return Integer.parseInt(wire.name().substring(WIRE.length()));
    }

    @Override
    public boolean accepts(ItemStack input) {
        return thicknessOn(input).isPresent() || MaterialItemLookup.contentOf(input).filter(WireBundling::isWire).isPresent();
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
