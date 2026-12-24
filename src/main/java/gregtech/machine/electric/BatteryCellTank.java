package gregtech.machine.electric;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/** The inside of a battery's cell, which is either empty or full. As in the original, nothing is left of a cell that is drained. */
public final class BatteryCellTank implements IFluidHandlerItem {
    private final Item filled;
    private final FluidStack filling;
    private ItemStack container;

    /** @param filled what an empty cell becomes */
    public BatteryCellTank(ItemStack container, Item filled, Fluid fluid, int amount) {
        this.container = container;
        this.filled = filled;
        this.filling = new FluidStack(fluid, amount);
    }

    private boolean isFull() {
        return container.is(filled);
    }

    @Override
    public ItemStack getContainer() {
        return container;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        // Of a stack of cells, only one could get the fluid.
        if (container.getCount() != 1 || isFull() || !FluidStack.isSameFluidSameComponents(resource, filling)
                || resource.getAmount() < filling.getAmount()) return 0;
        if (action.execute()) container = new ItemStack(filled);
        return filling.getAmount();
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.isSameFluidSameComponents(resource, filling) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        if (container.getCount() != 1 || !isFull() || maximum < filling.getAmount()) return FluidStack.EMPTY;
        if (action.execute()) container = ItemStack.EMPTY;
        return filling.copy();
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return isFull() ? filling.copy() : FluidStack.EMPTY;
    }

    @Override
    public int getTankCapacity(int tank) {
        return filling.getAmount();
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack fluid) {
        return FluidStack.isSameFluidSameComponents(fluid, filling);
    }
}
