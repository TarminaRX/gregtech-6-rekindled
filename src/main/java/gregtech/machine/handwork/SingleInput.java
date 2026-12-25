package gregtech.machine.handwork;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Slots of which one only takes a single item, whatever pipes would like to put in. The others can hold whole stacks. */
record SingleInput(IItemHandler slots, int input) implements IItemHandler {
    @Override
    public int getSlots() {
        return slots.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slots.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != input) return slots.insertItem(slot, stack, simulate);
        if (stack.isEmpty() || !slots.getStackInSlot(slot).isEmpty()) return stack;
        ItemStack rest = slots.insertItem(slot, stack.copyWithCount(1), simulate);
        return stack.copyWithCount(stack.getCount() - 1 + rest.getCount());
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return slots.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot == input ? 1 : slots.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slots.isItemValid(slot, stack);
    }
}
