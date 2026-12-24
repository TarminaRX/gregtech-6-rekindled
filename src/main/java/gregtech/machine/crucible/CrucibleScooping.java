package gregtech.machine.crucible;

import gregtech.machine.melting.MaterialMix;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.ProcessingStep;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Takes solid content out of the top of a crucible, as scrap. Without a shovel that burns the fingers if it is hot. */
record CrucibleScooping(CrucibleBlockEntity crucible, Player player) {
    private static final String SCRAP = "scrapGt";
    private static final long AMOUNT_PER_SCRAP = MaterialCatalog.get().form(SCRAP).amount();
    private static final long EFFORT_PER_SCRAP = 1000;
    private static final long EFFORT_FOR_REMAINS = 500;
    private static final float TIRING = 0.1F;

    /** @return whether the hand did anything. A container in it may still be good for something else */
    boolean byHand(InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack waiting = crucible.inventory().getStackInSlot(0);
        if (!waiting.isEmpty()) {
            if (!held.isEmpty()) return false;
            player.setItemInHand(hand, crucible.inventory().extractItem(0, waiting.getCount(), false));
            burnFingers();
            return true;
        }
        Material top = solidOnTop();
        if (top == null) return false;
        ItemStack scrap = scrapOf(top, 1);
        if (isTooLittle(top) || scrap.isEmpty()) {
            contents().remove(top, contents().amountOf(top));
        } else {
            if (held.isEmpty()) player.setItemInHand(hand, scrap);
            else if (ItemStack.isSameItemSameComponents(held, scrap) && held.getCount() < held.getMaxStackSize()) held.grow(1);
            else return false;
            contents().remove(top, AMOUNT_PER_SCRAP);
        }
        player.causeFoodExhaustion(TIRING);
        burnFingers();
        return true;
    }

    /** @return the effort, as for all tools */
    long withShovel() {
        Material top = solidOnTop();
        if (top == null) return 0;
        ItemStack scrap = isTooLittle(top) ? ItemStack.EMPTY
                : scrapOf(top, contents().amountOf(top) / AMOUNT_PER_SCRAP);
        if (scrap.isEmpty()) {
            contents().remove(top, contents().amountOf(top));
            player.causeFoodExhaustion(TIRING);
            return EFFORT_FOR_REMAINS;
        }
        int offered = scrap.getCount();
        player.getInventory().add(scrap);
        int taken = offered - scrap.getCount();
        contents().remove(top, taken * AMOUNT_PER_SCRAP);
        player.causeFoodExhaustion(TIRING * taken);
        return EFFORT_PER_SCRAP * taken;
    }

    /** Heavy things sink, so the lightest one is on top. Null if there is nothing, or if it is molten. */
    private Material solidOnTop() {
        Material top = contents().lightest();
        return top == null || crucible.process().isMolten(top) ? null : top;
    }

    private boolean isTooLittle(Material material) {
        return contents().amountOf(material) < AMOUNT_PER_SCRAP;
    }

    /** Groups such as "any wood" have no items, so they give what they become in the end. */
    private static ItemStack scrapOf(Material material, long count) {
        ItemStack scrap = MaterialItemLookup.stack(SCRAP, material, 1);
        if (scrap.isEmpty()) {
            String solid = material.resultOf(ProcessingStep.SOLIDIFYING).material();
            scrap = MaterialItemLookup.stack(SCRAP, MaterialCatalog.get().material(solid), 1);
        }
        return scrap.isEmpty() ? scrap : scrap.copyWithCount((int) Math.min(scrap.getMaxStackSize(), count));
    }

    private MaterialMix contents() {
        return crucible.process().contents();
    }

    private void burnFingers() {
        crucible.burnFingers(player);
    }
}
