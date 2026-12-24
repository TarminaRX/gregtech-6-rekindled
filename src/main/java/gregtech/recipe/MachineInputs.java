package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * What a machine has in its input slots and input tanks. Must not be modified.
 *
 * @param items  one entry per slot; empty slots are empty stacks
 * @param fluids one entry per tank; empty tanks are empty stacks
 */
public record MachineInputs(List<ItemStack> items, List<FluidStack> fluids) {

    public boolean isEmpty() {
        return itemCount() + fluidCount() == 0;
    }

    /** How many slots have something in them. */
    int itemCount() {
        return (int) items.stream().filter(item -> !item.isEmpty()).count();
    }

    /** How many tanks have something in them. */
    int fluidCount() {
        return (int) fluids.stream().filter(fluid -> !fluid.isEmpty()).count();
    }

    public MachineInputs copy() {
        return new MachineInputs(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList());
    }

    public boolean matches(MachineInputs other) {
        if (items.size() != other.items.size() || fluids.size() != other.fluids.size()) return false;
        for (int i = 0; i < items.size(); i++) if (!ItemStack.matches(items.get(i), other.items.get(i))) return false;
        for (int i = 0; i < fluids.size(); i++) if (!FluidStack.matches(fluids.get(i), other.fluids.get(i))) return false;
        return true;
    }
}
