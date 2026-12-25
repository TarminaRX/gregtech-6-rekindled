package gregtech.block.misc.portal;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** The slots behind the other end of a portal, whatever is there at the moment. */
record PortalItems(MiniPortalBlockEntity portal, Direction side) implements IItemHandler {
    private @Nullable IItemHandler slots() {
        return portal.isRemoved() ? null : portal.itemsBehind(side);
    }

    /** Whoever asks may still think of a block that is gone, so the slot can be too high. */
    private @Nullable IItemHandler slots(int slot) {
        IItemHandler slots = slots();
        return slots != null && slot < slots.getSlots() ? slots : null;
    }

    @Override
    public int getSlots() {
        IItemHandler slots = slots();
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
        return slots == null ? stack : slots.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        IItemHandler slots = slots(slot);
        return slots == null ? ItemStack.EMPTY : slots.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        IItemHandler slots = slots(slot);
        return slots == null ? 0 : slots.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        IItemHandler slots = slots(slot);
        return slots != null && slots.isItemValid(slot, stack);
    }
}
