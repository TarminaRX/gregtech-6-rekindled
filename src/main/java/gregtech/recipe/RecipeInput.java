package gregtech.recipe;

import net.minecraft.world.item.ItemStack;

/**
 * Something a recipe needs.
 *
 * @param item   what has to be there, and how much of it
 * @param isKept whether it stays, such as the mold in a press. The original writes this as a stack of 0 pieces
 */
public record RecipeInput(ItemStack item, boolean isKept) {

    public RecipeInput {
        if (item.isEmpty()) throw new IllegalArgumentException("A recipe cannot need an empty stack");
    }

    public static RecipeInput used(ItemStack item) {
        return new RecipeInput(item, false);
    }

    public static RecipeInput kept(ItemStack item) {
        return new RecipeInput(item.copyWithCount(1), true);
    }

    /** Whether a stack has enough of it. */
    public boolean isIn(ItemStack stack) {
        if (stack.getCount() < item.getCount()) return false;
        if (ItemStack.isSameItemSameComponents(stack, item)) return true;
        // A stack made before the defaults of its item were changed at startup still has the old ones. Only what was added counts.
        return ItemStack.isSameItem(stack, item) && stack.getComponentsPatch().equals(item.getComponentsPatch());
    }

    /** How many pieces are gone afterwards. */
    public int usedCount() {
        return isKept ? 0 : item.getCount();
    }
}
