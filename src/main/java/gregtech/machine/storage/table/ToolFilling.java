package gregtech.machine.storage.table;

import gregtech.fluid.FluidContainers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.Optional;

/** Pipes fill the buckets and bottles that lie among the tools, one at a time. */
record ToolFilling(IItemHandlerModifiable slots) implements IFluidHandler {
    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return true;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        for (int slot : TableSlots.TOOLS) {
            ItemStack container = slots.getStackInSlot(slot);
            Optional<FluidContainers.Filled> filled = FluidContainers.fill(container, resource);
            if (filled.isEmpty()) continue;
            int target = container.getCount() == 1 ? slot : roomFor(filled.get().container());
            if (target < 0) continue;
            if (action.execute()) {
                if (target != slot) slots.setStackInSlot(slot, container.copyWithCount(container.getCount() - 1));
                ItemStack present = target == slot ? ItemStack.EMPTY : slots.getStackInSlot(target);
                slots.setStackInSlot(target, filled.get().container().copyWithCount(present.getCount() + 1));
            }
            return filled.get().amount();
        }
        return 0;
    }

    /** A place among the tools for one more of these, or -1. */
    private int roomFor(ItemStack filled) {
        for (int slot : TableSlots.TOOLS) {
            ItemStack present = slots.getStackInSlot(slot);
            if (present.isEmpty() || ItemStack.isSameItemSameComponents(present, filled) && present.getCount() < filled.getMaxStackSize()) return slot;
        }
        return -1;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        return FluidStack.EMPTY;
    }
}
