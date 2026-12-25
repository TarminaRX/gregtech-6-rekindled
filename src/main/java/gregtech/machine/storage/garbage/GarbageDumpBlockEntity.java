package gregtech.machine.storage.garbage;

import gregtech.machine.storage.garbage.EnderGarbage.Fluid;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTFluids;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Drops one stack of the {@link EnderGarbage} per tick into what stands below, with as much of the fluids as fits. */
public final class GarbageDumpBlockEntity extends BlockEntity implements FittingAccess {
    public GarbageDumpBlockEntity(BlockPos pos, BlockState state) {
        super(GTStorage.GARBAGE_DUMP_ENTITY.get(), pos, state);
    }

    public @Nullable IItemHandler itemAccess(@Nullable Direction side) {
        return level instanceof ServerLevel serverLevel ? new ItemAccess(EnderGarbage.of(serverLevel)) : null;
    }

    public @Nullable IFluidHandler fluidAccess(@Nullable Direction side) {
        return level instanceof ServerLevel serverLevel ? new FluidAccess(EnderGarbage.of(serverLevel), false) : null;
    }

    /** Taps would rather have something that flows. */
    @Override
    public @Nullable IFluidHandler fittingFluids(Direction side) {
        return level instanceof ServerLevel serverLevel ? new FluidAccess(EnderGarbage.of(serverLevel), true) : null;
    }

    void tick() {
        BlockPos below = worldPosition.below();
        if (level.getBlockEntity(below) instanceof GarbageBinBlockEntity) return;
        EnderGarbage garbage = EnderGarbage.of((ServerLevel) level);
        if (!garbage.items().isEmpty()) dropItems(garbage, level.getCapability(Capabilities.ItemHandler.BLOCK, below, Direction.UP));
        if (!garbage.fluids().isEmpty()) dropFluids(garbage, level.getCapability(Capabilities.FluidHandler.BLOCK, below, Direction.UP));
    }

    private static void dropItems(EnderGarbage garbage, @Nullable IItemHandler target) {
        if (target == null) return;
        for (EnderGarbage.Items items : garbage.items()) {
            ItemStack stack = items.stack(items.stack(1).getMaxStackSize());
            if (stack.isEmpty()) continue;
            int moved = stack.getCount() - ItemHandlerHelper.insertItemStacked(target, stack, false).getCount();
            if (moved <= 0) continue;
            garbage.take(items, moved);
            return;
        }
    }

    private static void dropFluids(EnderGarbage garbage, @Nullable IFluidHandler target) {
        if (target == null) return;
        for (Fluid fluid : garbage.fluids()) {
            FluidStack stack = fluid.stack(Integer.MAX_VALUE);
            if (!stack.isEmpty()) garbage.take(fluid, target.fill(stack, IFluidHandler.FluidAction.EXECUTE));
        }
    }

    /** One slot for every kind of item. Nothing goes in. */
    private record ItemAccess(EnderGarbage garbage) implements IItemHandler {
        @Override
        public int getSlots() {
            return garbage.items().size();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < getSlots() ? garbage.items().get(slot).stack(Integer.MAX_VALUE) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot >= getSlots() || amount <= 0) return ItemStack.EMPTY;
            EnderGarbage.Items items = garbage.items().get(slot);
            ItemStack taken = items.stack(Math.min(amount, items.stack(1).getMaxStackSize()));
            if (!simulate) garbage.take(items, taken.getCount());
            return taken;
        }

        @Override
        public int getSlotLimit(int slot) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }

    /** One tank for every fluid. Nothing goes in. */
    private record FluidAccess(EnderGarbage garbage, boolean liquidsFirst) implements IFluidHandler {
        private List<Fluid> fluids() {
            return garbage.fluids();
        }

        @Override
        public int getTanks() {
            return Math.max(1, fluids().size());
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank < fluids().size() ? fluids().get(tank).stack(Integer.MAX_VALUE) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            for (Fluid fluid : fluids()) {
                if (FluidStack.isSameFluidSameComponents(fluid.stack(1), resource)) return drain(fluid, resource.getAmount(), action);
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            Fluid first = null;
            for (Fluid fluid : fluids()) {
                FluidStack stack = fluid.stack(1);
                if (stack.isEmpty()) continue;
                if (first == null) first = fluid;
                if (!liquidsFirst || !GTFluids.isGas(stack)) return drain(fluid, maximum, action);
            }
            return first == null ? FluidStack.EMPTY : drain(first, maximum, action);
        }

        private FluidStack drain(Fluid fluid, int maximum, FluidAction action) {
            FluidStack drained = fluid.stack(Math.max(0, maximum));
            if (action.execute()) garbage.take(fluid, drained.getAmount());
            return drained;
        }
    }
}
