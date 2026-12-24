package gregtech.recipe;

import gregtech.item.FluidDisplayItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * One thing a machine or hand-operated block can do.
 *
 * @param inputs        what is used up, one entry per input slot
 * @param outputs       items that come out
 * @param fluidOutputs  fluids that come out
 * @param energyPerTick energy the original lists as "EU/t", whatever type the machine really uses
 * @param duration      ticks it takes at exactly that energy
 */
public record MachineRecipe(List<ItemStack> inputs, List<ItemStack> outputs, List<FluidStack> fluidOutputs,
                            long energyPerTick, long duration) {

    public MachineRecipe {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        fluidOutputs = List.copyOf(fluidOutputs);
    }

    /** A recipe without fluids. */
    public MachineRecipe(List<ItemStack> inputs, List<ItemStack> outputs, long energyPerTick, long duration) {
        this(inputs, outputs, List.of(), energyPerTick, duration);
    }

    /** An item that shows players what the recipe makes. Fluids are only shown if there is no item. */
    public ItemStack icon() {
        if (!outputs.isEmpty()) return outputs.getFirst().copy();
        return fluidOutputs.isEmpty() ? ItemStack.EMPTY : FluidDisplayItem.of(fluidOutputs.getFirst());
    }

    public long totalEnergy() {
        return energyPerTick * duration;
    }
}
