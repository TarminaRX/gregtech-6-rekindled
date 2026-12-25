package gregtech.machine.pipeline;

import gregtech.registry.GTPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Shows the slots at the other end as its own. Things can be put into them, but not taken out. */
public final class ItemPipelineEndBlockEntity extends PipelineEndBlockEntity<IItemHandler> implements IItemHandler {
    public ItemPipelineEndBlockEntity(BlockPos pos, BlockState state) {
        super(GTPipelines.ITEM_END_ENTITY.get(), pos, state, Capabilities.ItemHandler.BLOCK);
    }

    @Override
    protected boolean fits(PipelineBlock pipe) {
        return pipe.isForItems();
    }

    @Override
    public int getSlots() {
        return atDestination(0, IItemHandler::getSlots);
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return atDestination(ItemStack.EMPTY, slots -> isThere(slots, slot) ? slots.getStackInSlot(slot) : ItemStack.EMPTY);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return atDestination(stack, slots -> isThere(slots, slot) ? slots.insertItem(slot, stack, simulate) : stack);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return atDestination(0, slots -> isThere(slots, slot) ? slots.getSlotLimit(slot) : 0);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return atDestination(false, slots -> isThere(slots, slot) && slots.isItemValid(slot, stack));
    }

    /** The other end may have changed since somebody counted its slots. */
    private static boolean isThere(IItemHandler slots, int slot) {
        return slot < slots.getSlots();
    }
}
