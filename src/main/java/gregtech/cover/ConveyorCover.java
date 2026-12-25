package gregtech.cover;

import gregtech.machine.AutomationAccess;
import gregtech.machine.ItemMover;
import gregtech.pipe.item.ItemPipeBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/** Moves a stack at a time between the block it hangs on and the one in front of it, or drops it if there is only space. */
public class ConveyorCover extends MovingCover {
    private static final int SLOWEST = 512;

    private final int interval;

    /** @param tier from 0 for ULV. Each one is twice as fast */
    public ConveyorCover(int tier) {
        this(tier, "conveyor");
    }

    ConveyorCover(int tier, String folder) {
        super(folder);
        interval = Math.max(1, SLOWEST >> tier);
    }

    @Override
    protected boolean fits(CoverSide side) {
        return CoverHosts.hasItems(side);
    }

    /** Item pipes push everything out by themselves. */
    @Override
    final boolean onlyPullsIn(CoverSide side) {
        return side.host().getBlockState().getBlock() instanceof ItemPipeBlock;
    }

    @Override
    protected void onPlaced(CoverSide side) {
        if (onlyPullsIn(side)) pullIn(side, true);
    }

    @Override
    protected final void beforeBlock(CoverSide side, long time) {
        if (time % interval == 0 && !side.isStopped()) move(side);
    }

    void move(CoverSide side) {
        move(side, side.items(), StackMover.ANY_SLOT, side.itemsInFront(), StackMover.ANY_SLOT);
    }

    /** @param hereSlot the slot of the block that counts, or {@link StackMover#ANY_SLOT} */
    static void move(CoverSide side, @Nullable IItemHandler here, int hereSlot, @Nullable IItemHandler there, int thereSlot) {
        if (here == null) return;
        if (there != null && pullsIn(side)) StackMover.move(there, thereSlot, here, hereSlot);
        else if (there != null) StackMover.move(here, hereSlot, there, thereSlot);
        else if (!pullsIn(side)) ItemMover.push(side.level(), side.pos(), side.side(), hereSlot == StackMover.ANY_SLOT ? here : only(here, hereSlot));
    }

    private static IItemHandler only(IItemHandler slots, int slot) {
        return new AutomationAccess(slots, (candidate, stack) -> candidate == slot, candidate -> candidate == slot);
    }

    @Override
    protected boolean blocksItemIn(CoverSide side, ItemStack stack) {
        return !pullsIn(side);
    }

    @Override
    protected boolean blocksItemOut(CoverSide side, ItemStack stack) {
        return pullsIn(side);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(interval == 1 ? line("conveyor_every_tick") : line("conveyor", interval));
        lines.accept(line("cover_controller"));
        lines.accept(line("screwdriver"));
    }
}
