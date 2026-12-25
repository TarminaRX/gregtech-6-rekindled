package gregtech.cover;

import gregtech.machine.AutomationAccess;
import gregtech.machine.ItemMover;
import gregtech.registry.GTCovers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Fetches a stack per second from anywhere in a network of item pipes and puts it into the block in front of it. Without a
 * filter it takes everything. Nothing else gets through this side of the pipe.
 */
public final class ItemRetrieverCover extends FilterCover<Item> {
    private static final int INTERVAL = 20;
    private static final int PHASE = 15;
    private static final int LARGEST_STACK = 64;

    public ItemRetrieverCover() {
        super("retrieveritem", GTCovers.FILTERED_ITEM);
    }

    @Override
    @Nullable Item in(ItemStack held) {
        return held.isEmpty() ? null : held.getItem();
    }

    @Override
    Component nameOf(Item item) {
        return item.getDescription();
    }

    @Override
    protected boolean fits(CoverSide side) {
        return side.host() instanceof ItemNetwork;
    }

    @Override
    protected boolean ticks() {
        return true;
    }

    /** It does not wait after a controller has started it again. */
    @Override
    protected void onStopped(CoverSide side, boolean stopped) {
        if (!stopped) side.setValue(1);
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        if (side.isStopped() || time % INTERVAL != PHASE && side.value() == 0) return;
        if (!(side.host() instanceof ItemNetwork pipe) || !pipe.hasCapacity()) return;
        side.setValue(0);
        IItemHandler target = side.itemsInFront();
        for (ItemNetwork.Stop stop : pipe.stops()) {
            if (stop.pipe() == pipe && stop.side() == side.side()) continue;
            if (!(target == null ? drop(side, stop.slots()) : moveStack(side, stop.slots(), target))) continue;
            pipe.onRetrieved(stop);
            return;
        }
    }

    private static boolean isWanted(CoverSide side, ItemStack offered) {
        Item wanted = side.stack().get(GTCovers.FILTERED_ITEM);
        return !offered.isEmpty() && (wanted == null || offered.is(wanted) != isInverted(side));
    }

    /** With nothing but space in front, the stack falls out. */
    private static boolean drop(CoverSide side, IItemHandler from) {
        for (int source = 0; source < from.getSlots(); source++) {
            ItemStack offered = from.extractItem(source, LARGEST_STACK, true);
            if (!isWanted(side, offered)) continue;
            int slot = source;
            ItemMover.push(side.level(), side.pos(), side.side(),
                    new AutomationAccess(from, (candidate, stack) -> false, candidate -> candidate == slot));
            return from.extractItem(source, LARGEST_STACK, true).getCount() < offered.getCount();
        }
        return false;
    }

    /** Moves the first stack that is wanted and has a place, from one slot into one other. */
    private static boolean moveStack(CoverSide side, IItemHandler from, IItemHandler to) {
        for (int source = 0; source < from.getSlots(); source++) {
            ItemStack offered = from.extractItem(source, LARGEST_STACK, true);
            if (!isWanted(side, offered)) continue;
            for (int slot = 0; slot < to.getSlots(); slot++) {
                int fits = offered.getCount() - to.insertItem(slot, offered, true).getCount();
                if (fits <= 0) continue;
                // It has found its own target at another pipe. As in the original, the next inventory gets its turn.
                if (to.getStackInSlot(slot) == from.getStackInSlot(source)) return false;
                to.insertItem(slot, from.extractItem(source, fits, false), false);
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean blocksItemIn(CoverSide side, ItemStack stack) {
        return true;
    }

    @Override
    protected boolean blocksItemOut(CoverSide side, ItemStack stack) {
        return true;
    }
}
