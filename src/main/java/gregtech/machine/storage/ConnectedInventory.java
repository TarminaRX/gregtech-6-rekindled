package gregtech.machine.storage;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * A block entity whose items a crafting table next to it can use as if they were its own, such as drawers and mass
 * storages. It does not matter which side they touch.
 */
public interface ConnectedInventory {
    /** Counts items that are exactly like this one, and may stop at a limit. */
    long countConnected(ItemStack kind, long limit);

    /** Takes one item out. Only called after {@link #countConnected} has found enough. */
    void takeConnected(ItemStack kind);

    /**
     * Puts something in, but only where there is some of the same kind already.
     *
     * @return what did not fit
     */
    ItemStack addConnected(ItemStack stack);

    /** The same for any number of ordinary slots. */
    interface OfSlots extends ConnectedInventory {
        IItemHandlerModifiable connectedSlots();

        @Override
        default long countConnected(ItemStack kind, long limit) {
            long count = 0;
            IItemHandler slots = connectedSlots();
            for (int slot = 0; slot < slots.getSlots() && count < limit; slot++) {
                ItemStack stack = slots.getStackInSlot(slot);
                if (ItemStack.isSameItemSameComponents(stack, kind)) count += stack.getCount();
            }
            return count;
        }

        @Override
        default void takeConnected(ItemStack kind) {
            IItemHandlerModifiable slots = connectedSlots();
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                ItemStack stack = slots.getStackInSlot(slot);
                if (!ItemStack.isSameItemSameComponents(stack, kind)) continue;
                slots.setStackInSlot(slot, stack.copyWithCount(stack.getCount() - 1));
                return;
            }
            throw new IllegalStateException("There is no " + kind + " to take");
        }

        @Override
        default ItemStack addConnected(ItemStack stack) {
            if (countConnected(stack, 1) == 0) return stack;
            ItemStack rest = stack;
            IItemHandler slots = connectedSlots();
            for (boolean isFree : new boolean[] {false, true}) {
                for (int slot = 0; slot < slots.getSlots() && !rest.isEmpty(); slot++) {
                    if (slots.getStackInSlot(slot).isEmpty() == isFree) rest = slots.insertItem(slot, rest, false);
                }
            }
            return rest;
        }
    }
}
