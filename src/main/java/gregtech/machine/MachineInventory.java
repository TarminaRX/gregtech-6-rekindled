package gregtech.machine;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The slots of a machine: first the inputs, then the outputs. */
public final class MachineInventory extends ItemStackHandler {
    private final int inputSlots;
    private final Runnable onChange;

    public MachineInventory(int inputSlots, int outputSlots, Runnable onChange) {
        super(inputSlots + outputSlots);
        this.inputSlots = inputSlots;
        this.onChange = onChange;
    }

    public int inputSlots() {
        return inputSlots;
    }

    public int outputSlots() {
        return getSlots() - inputSlots;
    }

    /** Slot number of an output, counting from 0. */
    public int outputSlot(int output) {
        return inputSlots + output;
    }

    public boolean isOutput(int slot) {
        return slot >= inputSlots;
    }

    /** Adds a whole stack to an output slot, or nothing if it does not fit completely. */
    public boolean addWhole(int slot, ItemStack stack) {
        if (!insertItem(slot, stack, true).isEmpty()) return false;
        insertItem(slot, stack, false);
        return true;
    }

    @Override
    protected void onContentsChanged(int slot) {
        onChange.run();
    }
}
