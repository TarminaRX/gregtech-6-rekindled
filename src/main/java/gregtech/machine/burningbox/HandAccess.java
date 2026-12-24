package gregtech.machine.burningbox;

import gregtech.machine.HeatDamage;
import gregtech.machine.MachineInventory;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Putting fuel in and taking ashes out by clicking the front. Reaching for hot ashes hurts. */
record HandAccess(SolidBurningBoxBlockEntity box, MachineInventory slots, long rate) {
    private static final int FUEL = SolidBurningBoxBlockEntity.FUEL_SLOT;
    private static final int ASHES = SolidBurningBoxBlockEntity.ASH_SLOT;

    void useEmptyHand(Player player) {
        if (!slots.getStackInSlot(ASHES).isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, takeAll(ASHES));
            burnFingers(player);
        } else if (!box.isLit()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, takeAll(FUEL));
        }
    }

    void useItem(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack fuel = slots.getStackInSlot(FUEL);
        ItemStack ashes = slots.getStackInSlot(ASHES);
        if (fuel.isEmpty()) {
            if (SolidFuel.of(held).isPresent()) player.setItemInHand(hand, slots.insertItem(FUEL, held, false));
        } else if (ItemStack.isSameItemSameComponents(held, fuel)) {
            player.setItemInHand(hand, slots.insertItem(FUEL, held, false));
        } else if (ItemStack.isSameItemSameComponents(held, ashes)) {
            held.grow(slots.extractItem(ASHES, held.getMaxStackSize() - held.getCount(), false).getCount());
            burnFingers(player);
        }
    }

    private ItemStack takeAll(int slot) {
        return slots.extractItem(slot, Integer.MAX_VALUE, false);
    }

    private void burnFingers(Player player) {
        if (box.isLit()) HeatDamage.apply(player, Math.clamp(rate / 20F, 1, 5));
    }
}
