package gregtech.machine.handwork;

import gregtech.tool.EffectStrength;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Somebody who works at a block, and the inventory that things come from and go to. */
record Hand(Player player) {
    ItemStack held() {
        return player.getInventory().getSelected();
    }

    /** Machines that pretend to be players do not count. */
    boolean isAlive() {
        return !player.isFakePlayer();
    }

    /**
     * Puts a whole stack into the inventory, or nothing.
     *
     * <p>Unlike vanilla, the original never splits a stack. Equal items anywhere but in the hand come first.
     *
     * @param handFirst whether the hand comes before empty slots, or after them
     */
    boolean take(ItemStack stack, boolean handFirst) {
        if (stack.isEmpty()) return false;
        Inventory inventory = player.getInventory();
        IntPredicate free = slot -> inventory.getItem(slot).isEmpty();
        IntPredicate joinable = slot -> !free.test(slot) && canJoin(inventory.getItem(slot), stack);
        IntStream hand = IntStream.of(inventory.selected).filter(free.or(joinable));
        IntStream others = slotsExcept(inventory.selected).filter(free);
        var slot = Stream.of(slotsExcept(inventory.selected).filter(joinable), handFirst ? hand : others, handFirst ? others : hand)
                .flatMapToInt(slots -> slots).findFirst();
        if (slot.isEmpty()) return false;
        inventory.setItem(slot.getAsInt(), stack.copyWithCount(inventory.getItem(slot.getAsInt()).getCount() + stack.getCount()));
        return true;
    }

    /** The same, but what does not fit falls to the ground. */
    void give(ItemStack stack, boolean handFirst) {
        give(stack, handFirst, player.position());
    }

    void give(ItemStack stack, boolean handFirst, Vec3 ground) {
        if (stack.isEmpty() || take(stack, handFirst)) return;
        player.level().addFreshEntity(new ItemEntity(player.level(), ground.x, ground.y, ground.z, stack.copy(), 0, 0, 0));
    }

    /** Swaps one of the held items for another, such as an empty bucket for a full one. */
    void replaceOne(ItemStack replacement) {
        held().shrink(1); // Even in creative mode, as in the original.
        give(replacement, true);
    }

    /** Mining fatigue makes any work harder. */
    void exhaust(float amount) {
        player.causeFoodExhaustion(amount * EffectStrength.of(player, MobEffects.DIG_SLOWDOWN));
    }

    void playCollect() {
        float pitch = ((player.getRandom().nextFloat() - player.getRandom().nextFloat()) * 0.7F + 1) * 2;
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2F, pitch);
    }

    private static IntStream slotsExcept(int hand) {
        return IntStream.range(0, Inventory.INVENTORY_SIZE).filter(slot -> slot != hand);
    }

    private static boolean canJoin(ItemStack present, ItemStack added) {
        return ItemStack.isSameItemSameComponents(present, added) && present.getCount() + added.getCount() <= present.getMaxStackSize();
    }
}
