package gregtech.machine.tank;

import gregtech.registry.GTDataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/** The tank of a barrel in the inventory. Unlike one in the world, it refuses what it cannot hold. */
record BarrelItemTank(ItemStack stack, BarrelBlock block) implements IFluidHandlerItem {
    @Override
    public ItemStack getContainer() {
        return stack;
    }

    /** Several barrels in one stack would all get the fluid that only one of them was given. */
    private boolean isOpen() {
        return stack.getCount() == 1 && !contents().sealed();
    }

    private BarrelContents contents() {
        return BarrelItem.contentsOf(stack);
    }

    private LargeTank tank() {
        LargeTank tank = new LargeTank(block.capacity(), () -> {});
        contents().putInto(tank);
        return tank;
    }

    private void save(LargeTank tank) {
        BarrelContents before = contents();
        BarrelContents after = BarrelContents.of(tank, before.autoOutput(), before.sealed(), before.sealedTicks());
        if (after.equals(BarrelContents.EMPTY)) stack.remove(GTDataComponents.BARREL_CONTENTS);
        else stack.set(GTDataComponents.BARREL_CONTENTS, after);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isOpen() || !block.allows(resource)) return 0;
        LargeTank tank = tank();
        int filled = tank.fill(resource, action);
        if (action.execute()) save(tank);
        return filled;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        boolean isSame = FluidStack.isSameFluidSameComponents(getFluidInTank(0), resource);
        return isSame ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int maximum, FluidAction action) {
        if (!isOpen()) return FluidStack.EMPTY;
        LargeTank tank = tank();
        FluidStack drained = tank.drain(maximum, action);
        if (action.execute()) save(tank);
        return drained;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return tank().contents();
    }

    @Override
    public int getTankCapacity(int tank) {
        return tank().getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack fluid) {
        return block.allows(fluid);
    }
}
