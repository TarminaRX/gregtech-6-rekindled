package gregtech.block.anvil;

import gregtech.recipe.AnvilRecipes;
import gregtech.registry.GTTools;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One click of a player on an anvil: puts an item onto it, takes one off, or shares a stack between both halves. */
record AnvilClick(AnvilBlockEntity anvil, Player player, ItemStack held) {

    void perform(boolean onTop, int slot) {
        if (onTop) {
            if (hasHammer(anvil)) {
                // A hammer covers the whole anvil, so it does not matter which half is clicked.
                take(anvil.item(0).isEmpty() ? 1 : 0);
                return;
            }
            if (!held.isEmpty()) {
                if (belongsHere()) insert(slot);
                return;
            }
            if (!anvil.item(slot).isEmpty()) {
                take(slot);
                return;
            }
        }
        shareBetweenHalves();
    }

    static boolean hasHammer(AnvilBlockEntity anvil) {
        return anvil.items().stream().anyMatch(stack -> stack.is(GTTools.HARD_HAMMERS));
    }

    private boolean belongsHere() {
        return held.is(GTTools.HARD_HAMMERS) && anvil.isEmpty() || AnvilRecipes.accepts(held);
    }

    private void insert(int slot) {
        ItemStack present = anvil.item(slot);
        if (!present.isEmpty() && !ItemStack.isSameItemSameComponents(present, held)) return;
        int moved = Math.min(held.getCount(), held.getMaxStackSize() - present.getCount());
        if (moved <= 0) return;

        anvil.setItem(slot, held.copyWithCount(present.getCount() + moved));
        held.shrink(moved);
        player.level().playSound(null, anvil.getBlockPos(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 1);
    }

    private void take(int slot) {
        ItemStack taken = anvil.item(slot);
        anvil.setItem(slot, ItemStack.EMPTY);
        handOver(taken);
    }

    /** Splits the only stack in two equal ones. If that is not possible, the player gets the odd item. */
    private void shareBetweenHalves() {
        if (anvil.item(0).isEmpty() == anvil.item(1).isEmpty()) return;
        ItemStack stack = anvil.item(anvil.item(0).isEmpty() ? 1 : 0);

        ItemStack half = stack.copyWithCount(stack.getCount() / 2);
        ItemStack oddItem = stack.copyWithCount(stack.getCount() % 2);
        anvil.setItem(0, half);
        anvil.setItem(1, half.copy());
        handOver(oddItem);
    }

    private void handOver(ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else {
            anvil.give(player, stack);
        }
    }
}
