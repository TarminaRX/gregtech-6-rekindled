package gregtech.machine.hopper;

import gregtech.pipe.item.StackTransfer.Rule;
import gregtech.registry.GTHoppers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Moves up to a stack at once, and only in portions of a certain size if somebody sets it to one. */
public final class PlainHopperBlockEntity extends HopperBlockEntity {
    public PlainHopperBlockEntity(BlockPos pos, BlockState state) {
        super(GTHoppers.HOPPER_ENTITY.get(), pos, state);
    }

    @Override
    protected boolean mayInsert(int slot, @Nullable Direction side) {
        return side != front();
    }

    @Override
    protected boolean mayExtract(int slot, @Nullable Direction side) {
        return side != front();
    }

    @Override
    protected int slotLimit() {
        return setting().slotLimit();
    }

    @Override
    protected boolean collectsInto(int slot) {
        return true;
    }

    @Override
    protected int push(Direction front) {
        int portion = Math.max(1, setting().amount());
        int moved = 0;
        while (moved + portion <= HopperSetting.FULL_STACK) {
            int most = setting().amount() <= 0 ? HopperSetting.FULL_STACK - moved : portion;
            int now = pushOnce(front, inventory(), Rule.amounts(HopperSetting.FULL_STACK, most, portion));
            moved += now;
            if (now <= 0 || setting().exact()) break;
        }
        return moved;
    }

    /** Puts equal items together, and leaves no gaps in front. */
    @Override
    protected int sort(boolean hasWorked) {
        if (!hasWorked) return 0;
        int moved = 0;
        for (int to = 0; to < inventory().getSlots(); to++) {
            for (int from = to + 1; from < inventory().getSlots(); from++) {
                ItemStack moving = inventory().getStackInSlot(from);
                if (moving.isEmpty()) continue;
                int full = Math.min(slotLimit(), moving.getMaxStackSize());
                ItemStack present = inventory().getStackInSlot(to);
                if (!present.isEmpty() && (present.getCount() >= full || !ItemStack.isSameItemSameComponents(present, moving))) continue;
                moved += shift(from, to);
                if (inventory().getStackInSlot(to).getCount() >= full) break;
            }
        }
        return moved;
    }

    @Override
    void addSnowball() {
        for (int slot = inventory().getSlots() - 1; slot >= 0; slot--) {
            if (inventory().insertItem(slot, new ItemStack(Items.SNOWBALL), false).isEmpty()) return;
        }
    }
}
