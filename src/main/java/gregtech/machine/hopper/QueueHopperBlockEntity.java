package gregtech.machine.hopper;

import gregtech.machine.AutomationAccess;
import gregtech.pipe.item.StackTransfer.Rule;
import gregtech.registry.GTHoppers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Items go in at the first slot, move up as far as they can, and only leave from the last one. */
public final class QueueHopperBlockEntity extends HopperBlockEntity {
    private final IItemHandler exit = new AutomationAccess(inventory(), (slot, stack) -> isLast(slot), this::isLast);

    public QueueHopperBlockEntity(BlockPos pos, BlockState state) {
        super(GTHoppers.QUEUE_HOPPER_ENTITY.get(), pos, state);
    }

    private boolean isLast(int slot) {
        return slot == inventory().getSlots() - 1;
    }

    @Override
    protected boolean mayInsert(int slot, @Nullable Direction side) {
        return slot == 0;
    }

    @Override
    protected boolean mayExtract(int slot, @Nullable Direction side) {
        return isLast(slot) && side != front();
    }

    @Override
    protected int slotLimit() {
        return setting().amount();
    }

    /** Only where they leave again. They have been last in line long enough. */
    @Override
    protected boolean collectsInto(int slot) {
        return isLast(slot);
    }

    @Override
    protected int push(Direction front) {
        int largest = setting().amount();
        int moved = 0;
        while (moved < largest) {
            int now = pushOnce(front, exit, Rule.amounts(largest, largest - moved, 1));
            if (now <= 0) break;
            moved += now;
        }
        return moved;
    }

    /** Everything moves up until nothing can any more, also while it rests. */
    @Override
    protected int sort(boolean hasWorked) {
        int moved = 0;
        for (int before = -1; before != moved;) {
            before = moved;
            for (int slot = 1; slot < inventory().getSlots(); slot++) moved += shift(slot - 1, slot);
        }
        return moved;
    }

    @Override
    void addSnowball() {
        inventory().insertItem(inventory().getSlots() - 1, new ItemStack(Items.SNOWBALL), false);
    }
}
