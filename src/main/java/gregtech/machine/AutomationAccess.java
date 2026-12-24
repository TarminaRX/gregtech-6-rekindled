package gregtech.machine;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.BiPredicate;
import java.util.function.IntPredicate;

/**
 * What pipes and hoppers may do with an inventory.
 *
 * @param mayInsert  whether a stack may go into a slot
 * @param mayExtract whether a slot may be emptied
 */
public record AutomationAccess(
        IItemHandler inventory, BiPredicate<Integer, ItemStack> mayInsert, IntPredicate mayExtract) implements IItemHandler {

    @Override
    public int getSlots() {
        return inventory.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inventory.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return isItemValid(slot, stack) ? inventory.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return mayExtract.test(slot) ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return inventory.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !stack.isEmpty() && mayInsert.test(slot, stack);
    }
}
