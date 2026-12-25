package gregtech.machine.storage.mass;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A mass storage as other blocks see it, with the original's two slots.
 *
 * <p>Items go into the first, which is always empty, and come out of the second. That one can show far more than a stack,
 * but gives only one at a time.
 */
record MassStorageSlots(MassStorageBlockEntity storage, @Nullable Direction side) implements IItemHandler {
    static final int INPUT = 0;
    static final int CONTENT = 1;

    @Override
    public int getSlots() {
        return 2;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot == CONTENT ? storage.storedKind().copyWithCount(storage.amount()) : ItemStack.EMPTY;
    }

    /** What goes out below by itself does not come back in there. */
    private boolean isOpen() {
        return side != Direction.DOWN || !storage.has(MassStorageContents.FILLS_BELOW);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != INPUT || !isOpen()) return stack;
        int inserted = storage.insert(stack, simulate);
        return inserted == 0 ? stack : stack.copyWithCount(stack.getCount() - inserted);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return slot == CONTENT ? storage.extract(amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return storage.block().capacity();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == INPUT && isOpen() && storage.accepts(stack);
    }
}
