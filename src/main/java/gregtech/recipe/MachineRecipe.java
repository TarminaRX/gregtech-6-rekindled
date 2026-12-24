package gregtech.recipe;

import gregtech.item.FluidDisplayItem;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * One thing a machine or hand-operated block can do.
 *
 * @param inputs        items it needs, one entry per input slot
 * @param outputs       items that can come out, one entry per output slot; see {@link #roll} for what really does
 * @param fluidInputs   fluids it needs
 * @param fluidOutputs  fluids that come out
 * @param energyPerTick energy the original lists as "EU/t", whatever type the machine really uses
 * @param duration      ticks it takes at exactly that energy
 */
public record MachineRecipe(List<RecipeInput> inputs, List<RecipeOutput> outputs,
                            List<FluidStack> fluidInputs, List<FluidStack> fluidOutputs, long energyPerTick, long duration) {

    public MachineRecipe {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        fluidInputs = List.copyOf(fluidInputs);
        fluidOutputs = List.copyOf(fluidOutputs);
    }

    /** A recipe that uses up all of its items and needs no fluid. */
    public MachineRecipe(List<ItemStack> inputs, List<RecipeOutput> outputs, List<FluidStack> fluidOutputs,
                         long energyPerTick, long duration) {
        this(inputs.stream().map(RecipeInput::used).toList(), outputs, List.of(), fluidOutputs, energyPerTick, duration);
    }

    /** A recipe without fluids whose items always come out. */
    public MachineRecipe(List<ItemStack> inputs, List<ItemStack> outputs, long energyPerTick, long duration) {
        this(inputs, outputs.stream().map(RecipeOutput::certain).toList(), List.of(), energyPerTick, duration);
    }

    /**
     * Decides what comes out when the recipe runs a number of times at once.
     *
     * @return new stacks in the order of {@link #outputs}. Those without luck are empty, so that all others still end
     *         up in their own slot.
     */
    public List<ItemStack> roll(RandomSource random, int runs) {
        return outputs.stream().map(output -> output.roll(random, runs)).toList();
    }

    /** An item that shows players what the recipe makes. Fluids are only shown if there is no item. */
    public ItemStack icon() {
        if (!outputs.isEmpty()) return outputs.getFirst().item().copy();
        return fluidOutputs.isEmpty() ? ItemStack.EMPTY : FluidDisplayItem.of(fluidOutputs.getFirst());
    }

    public long totalEnergy() {
        return energyPerTick * duration;
    }
}
