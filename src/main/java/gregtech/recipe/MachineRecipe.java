package gregtech.recipe;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * One thing a machine or hand-operated block can do.
 *
 * @param inputs        what is used up, one entry per input slot
 * @param outputs       what comes out
 * @param energyPerTick energy the original lists as "EU/t", whatever type the machine really uses
 * @param duration      ticks it takes at exactly that energy
 */
public record MachineRecipe(List<ItemStack> inputs, List<ItemStack> outputs, long energyPerTick, long duration) {

    public MachineRecipe {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
    }

    public long totalEnergy() {
        return energyPerTick * duration;
    }
}
