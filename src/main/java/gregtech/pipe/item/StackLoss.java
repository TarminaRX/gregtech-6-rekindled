package gregtech.pipe.item;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

/** What happens to the contents of a block that is gone. */
public final class StackLoss {
    private static final int CHANCE_TO_SURVIVE = 3;

    private StackLoss() {}

    /** In the original, an explosion destroys each slot with a chance of two thirds. */
    public static void explode(ItemStackHandler inventory, RandomSource random) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (random.nextInt(CHANCE_TO_SURVIVE) != 0) inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    public static void drop(ItemStackHandler inventory, Level level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(slot));
        }
    }
}
