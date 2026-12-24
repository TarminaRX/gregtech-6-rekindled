package gregtech.machine.basic;

import gregtech.machine.MachineInventory;
import gregtech.recipe.MachineRecipe;
import net.minecraft.world.item.ItemStack;

/** Takes the ingredients of a recipe out of the input slots. They may be in any order. */
record RecipeInputs(MachineInventory inventory, MachineRecipe recipe) {

    /** Uses up the ingredients as often as possible, at most {@code runs} times. Returns how often it worked. */
    int consume(int runs) {
        int done = 0;
        while (done < runs && recipe.inputs().stream().allMatch(ingredient -> slotWith(ingredient) >= 0)) {
            for (ItemStack ingredient : recipe.inputs()) {
                inventory.extractItem(slotWith(ingredient), ingredient.getCount(), false);
            }
            done++;
        }
        return done;
    }

    private int slotWith(ItemStack ingredient) {
        for (int slot = 0; slot < inventory.inputSlots(); slot++) {
            ItemStack present = inventory.getStackInSlot(slot);
            if (present.getCount() >= ingredient.getCount() && ItemStack.isSameItemSameComponents(present, ingredient)) return slot;
        }
        return -1;
    }
}
