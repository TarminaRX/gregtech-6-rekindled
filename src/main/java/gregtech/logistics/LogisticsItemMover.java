package gregtech.logistics;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Moves one stack from one slot into one other, like the original's {@code ST.move}. */
final class LogisticsItemMover {
    /** What a cover allows if no size is set. */
    static final int ANY_SIZE = 0;
    private static final int LARGEST = 64;

    private LogisticsItemMover() {}

    /**
     * @param filter   what may be moved, or null for anything
     * @param takeSize the exact number of items to take, or {@link #ANY_SIZE}
     * @param fillSize the size a stack has to have afterwards, or {@link #ANY_SIZE}
     * @param lost     gets what the target refused although it had agreed, and the source does not take back
     * @return how many items were moved
     */
    static int move(IItemHandler from, IItemHandler to, @Nullable Predicate<ItemStack> filter, int takeSize, int fillSize, Consumer<ItemStack> lost) {
        int most = takeSize == ANY_SIZE ? LARGEST : takeSize;
        int least = takeSize == ANY_SIZE ? 1 : takeSize;
        for (int source = 0; source < from.getSlots(); source++) {
            ItemStack present = from.getStackInSlot(source);
            if (present.isEmpty() || filter != null && !filter.test(present)) continue;
            ItemStack offered = from.extractItem(source, most, true);
            if (offered.isEmpty() || offered.getCount() < least) continue;
            for (int target = 0; target < to.getSlots(); target++) {
                // The very same slot, seen from two covers. The original gives up here as well.
                if (to.getStackInSlot(target) == present) return 0;
                int count = fitting(offered, to, target, most, fillSize);
                if (count < least) continue;
                return execute(from, source, to, target, count, lost);
            }
        }
        return 0;
    }

    private static int fitting(ItemStack offered, IItemHandler to, int slot, int most, int fillSize) {
        ItemStack present = to.getStackInSlot(slot);
        int limit = to.getSlotLimit(slot);
        // Mass storage has more in a slot than any stack, so there is no size to fill up to.
        boolean isBulk = limit > Item.ABSOLUTE_MAX_STACK_SIZE;
        int before = isBulk ? 0 : present.getCount();
        if (before > 0 && !ItemStack.isSameItemSameComponents(present, offered)) return 0;
        int room = Math.min(Math.min(fillSize == ANY_SIZE ? LARGEST : fillSize, offered.getMaxStackSize()), limit) - before;
        room = Math.min(room, most);
        // As in the original, this is about the room, so a smaller stack can still begin to fill it.
        if (room <= 0 || room + before < fillSize) return 0;
        int count = Math.min(room, offered.getCount());
        return count - to.insertItem(slot, offered.copyWithCount(count), true).getCount();
    }

    private static int execute(IItemHandler from, int source, IItemHandler to, int target, int count, Consumer<ItemStack> lost) {
        ItemStack taken = from.extractItem(source, count, false);
        int amount = taken.getCount();
        ItemStack rest = taken.isEmpty() ? taken : to.insertItem(target, taken, false);
        int moved = amount - rest.getCount();
        if (!rest.isEmpty()) rest = from.insertItem(source, rest, false);
        if (!rest.isEmpty()) lost.accept(rest);
        return moved;
    }
}
