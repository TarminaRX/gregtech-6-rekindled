package gregtech.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** How machines pull items in and push them out by themselves. */
public final class ItemMover {
    private ItemMover() {}

    /** Fetches everything that fits from the inventory next to a side. */
    public static void pull(Level level, BlockPos pos, Direction side, @Nullable IItemHandler machine) {
        IItemHandler neighbour = neighbour(level, pos, side);
        if (neighbour != null && machine != null) moveAll(neighbour, machine);
    }

    /** Puts everything into the inventory next to a side. If there is only open space, one stack drops out. */
    public static void push(Level level, BlockPos pos, Direction side, @Nullable IItemHandler machine) {
        if (machine == null) return;
        IItemHandler neighbour = neighbour(level, pos, side);
        if (neighbour != null) moveAll(machine, neighbour);
        else eject(level, pos.relative(side), machine);
    }

    private static @Nullable IItemHandler neighbour(Level level, BlockPos pos, Direction side) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(side), side.getOpposite());
    }

    private static void moveAll(IItemHandler from, IItemHandler to) {
        for (int source = 0; source < from.getSlots(); source++) {
            for (int target = 0; target < to.getSlots(); target++) {
                ItemStack offered = from.extractItem(source, Integer.MAX_VALUE, true);
                if (offered.isEmpty()) break;
                int fits = offered.getCount() - to.insertItem(target, offered, true).getCount();
                if (fits > 0) to.insertItem(target, from.extractItem(source, fits, false), false);
            }
        }
    }

    private static void eject(Level level, BlockPos target, IItemHandler from) {
        BlockState state = level.getBlockState(target);
        if (state.is(BlockTags.RAILS)) return;
        boolean burns = state.getBlock() instanceof BaseFireBlock || state.getFluidState().is(FluidTags.LAVA);
        if (!burns && !state.getCollisionShape(level, target).isEmpty()) return;

        for (int slot = 0; slot < from.getSlots(); slot++) {
            ItemStack stack = from.extractItem(slot, Integer.MAX_VALUE, false);
            if (stack.isEmpty()) continue;
            if (!burns) drop(level, target, stack);
            return;
        }
    }

    private static void drop(Level level, BlockPos target, ItemStack stack) {
        Vec3 center = Vec3.atCenterOf(target);
        level.addFreshEntity(new ItemEntity(level, center.x, center.y, center.z, stack, 0, 0, 0));
    }
}
