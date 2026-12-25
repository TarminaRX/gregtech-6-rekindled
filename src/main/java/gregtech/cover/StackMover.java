package gregtech.cover;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** Moves one stack at a time, as conveyors and robot arms do. */
final class StackMover {
    static final int ANY_SLOT = -1;

    private StackMover() {}

    /**
     * Moves the first stack that has a place on the other side, from one slot into one other.
     *
     * @param fromSlot the only slot to take from, or {@link #ANY_SLOT}
     * @param toSlot   the only slot to put into, or {@link #ANY_SLOT}
     */
    static void move(IItemHandler from, int fromSlot, IItemHandler to, int toSlot) {
        for (int source = first(fromSlot); source < end(from, fromSlot); source++) {
            ItemStack offered = from.extractItem(source, Integer.MAX_VALUE, true);
            if (offered.isEmpty()) continue;
            for (int target = first(toSlot); target < end(to, toSlot); target++) {
                int fits = offered.getCount() - to.insertItem(target, offered, true).getCount();
                if (fits <= 0) continue;
                to.insertItem(target, from.extractItem(source, fits, false), false);
                return;
            }
        }
    }

    private static int first(int slot) {
        return slot == ANY_SLOT ? 0 : slot;
    }

    private static int end(IItemHandler slots, int slot) {
        return slot == ANY_SLOT ? slots.getSlots() : Math.min(slot + 1, slots.getSlots());
    }
}
