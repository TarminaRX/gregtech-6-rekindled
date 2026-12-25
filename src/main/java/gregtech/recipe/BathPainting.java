package gregtech.recipe;

import gregtech.paint.Painting;
import gregtech.registry.GTFluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Dyes machines, pipes and everything else that takes paint, and bleaches them with chlorine. Like {@link BathTreatments},
 * the original works this out while the machine runs, and only if nothing in it is part of an ordinary recipe.
 */
final class BathPainting implements FluidRecipeSource {
    private static final long DURATION = 512;
    private static final String BLEACH = "chlorine";
    /** An eighth of what is in a dust. */
    private static final int BLEACH_NEEDED = 125;

    private final List<CandidateSource> ordinary;

    /** @param ordinary recipes that come first */
    BathPainting(List<CandidateSource> ordinary) {
        this.ordinary = ordinary;
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        FluidStack fluid = inputs.fluids().isEmpty() ? FluidStack.EMPTY : inputs.fluids().getFirst();
        if (fluid.isEmpty()) return Optional.empty();
        boolean isBleach = fluid.is(GTFluids.get(BLEACH));
        Optional<BathDyes> dye = isBleach ? Optional.empty() : BathDyes.of(fluid);
        if (!isBleach && dye.isEmpty() || ordinary.stream().anyMatch(source -> !source.candidates(inputs).isEmpty())) return Optional.empty();
        for (ItemStack item : inputs.items()) {
            if (item.isEmpty() || !Painting.canPaint(item)) continue;
            ItemStack result = isBleach ? Painting.stripped(item) : Painting.painted(item, dye.orElseThrow().color());
            // What has no paint is not in the way of others, but what has this colour already is.
            if (result.isEmpty() && isBleach) continue;
            if (result.isEmpty()) return Optional.empty();
            FluidStack needed = isBleach ? fluid.copyWithAmount(BLEACH_NEEDED) : dye.orElseThrow().part(1, 8);
            return Optional.of(new MachineRecipe(List.of(RecipeInput.used(item.copyWithCount(1))), List.of(RecipeOutput.certain(result)),
                    List.of(needed), List.of(), 0, DURATION)).filter(inputs::areEnoughFor);
        }
        return Optional.empty();
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return Painting.canPaint(input);
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return input.is(GTFluids.get(BLEACH)) || BathDyes.of(input).isPresent();
    }

    /** The original works these out in the machine, and NEI never listed them. */
    @Override
    public Stream<MachineRecipe> examples(Level level) {
        return Stream.empty();
    }
}
