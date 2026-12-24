package gregtech.block.anvil;

import gregtech.recipe.AnvilRecipes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** How hoppers and pipes see an anvil: they can put things onto it but never take any away. */
public record AnvilAutomation(AnvilBlockEntity anvil) implements IItemHandler {
    @Override
    public int getSlots() {
        return AnvilBlockEntity.SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return anvil.item(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        ItemStack present = anvil.item(slot);
        if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, stack)) return stack;

        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - present.getCount());
        if (moved <= 0) return stack;
        if (!simulate) anvil.setItem(slot, stack.copyWithCount(present.getCount() + moved));
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !AnvilClick.hasHammer(anvil) && AnvilRecipes.accepts(stack);
    }
}
