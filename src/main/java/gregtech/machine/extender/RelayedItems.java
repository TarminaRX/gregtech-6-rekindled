package gregtech.machine.extender;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** The slots behind one side of an extender, whatever is there at the moment. */
record RelayedItems(ExtenderBlockEntity extender, @Nullable Direction side) implements IItemHandler {
    /** Whoever asks may still think of a block that is gone, so the slot can be too high. */
    private @Nullable IItemHandler slots(int slot) {
        IItemHandler slots = extender.isRemoved() ? null : extender.itemsBehind(side);
        return slots != null && slot < slots.getSlots() ? slots : null;
    }

    @Override
    public int getSlots() {
        IItemHandler slots = extender.isRemoved() ? null : extender.itemsBehind(side);
        return slots == null ? 0 : slots.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        IItemHandler slots = slots(slot);
        return slots == null ? ItemStack.EMPTY : slots.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        IItemHandler slots = slots(slot);
        return slots == null || stack.isEmpty() || !extender.lets(side, stack) ? stack : slots.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        IItemHandler slots = slots(slot);
        return slots == null || !extender.lets(side, slots.getStackInSlot(slot)) ? ItemStack.EMPTY : slots.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        IItemHandler slots = slots(slot);
        return slots == null ? 0 : slots.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        IItemHandler slots = slots(slot);
        return slots != null && extender.lets(side, stack) && slots.isItemValid(slot, stack);
    }
}
