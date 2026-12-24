package gregtech.machine;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The slots of a machine: first the inputs, then the outputs. */
public final class MachineInventory extends ItemStackHandler {
    private final int inputSlots;
    private final int slotLimit;
    private final Runnable onChange;

    /** @param slotLimit how many items fit into a slot, whatever they are */
    public MachineInventory(int inputSlots, int outputSlots, int slotLimit, Runnable onChange) {
        super(inputSlots + outputSlots);
        this.slotLimit = slotLimit;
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

    @Override
    public int getSlotLimit(int slot) {
        return slotLimit;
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
