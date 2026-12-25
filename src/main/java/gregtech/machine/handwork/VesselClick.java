package gregtech.machine.handwork;

import gregtech.fluid.FluidContainers;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** One click of a player on a mixing bowl or a bathing pot. */
record VesselClick(VesselBlockEntity vessel, Hand hand) {
    private static final float BOWL_ENERGY_PER_EXHAUSTION = 250;
    private static final float POT_ENERGY_PER_EXHAUSTION = 1000;

    /** Does the first thing that makes sense, in the original's order. */
    void perform(boolean onTop, boolean inTheMiddle) {
        if (onTop && work()) return;
        if (takeResult()) return;
        if (pourIn()) return;
        if (inTheMiddle ? putIn() || vessel.tanks().fillHeld(hand) : vessel.tanks().fillHeld(hand) || putIn()) return;
        takeBack();
    }

    private boolean work() {
        return vessel.work().map(recipe -> {
            float energy = Math.abs(recipe.totalEnergy());
            hand.exhaust(vessel.kind() == VesselKind.BOWL ? energy / BOWL_ENERGY_PER_EXHAUSTION : Math.max(1, energy) / POT_ENERGY_PER_EXHAUSTION);
            return true;
        }).orElse(false);
    }

    private boolean takeResult() {
        for (int slot = VesselBlockEntity.INPUTS; slot < vessel.slots().getSlots(); slot++) if (take(slot, false)) return true;
        return false;
    }

    /** What was put in only comes out again once there are no results. */
    private void takeBack() {
        for (int slot = VesselBlockEntity.INPUTS; slot < vessel.slots().getSlots(); slot++) if (!vessel.slots().getStackInSlot(slot).isEmpty()) return;
        for (int slot = 0; slot < VesselBlockEntity.INPUTS; slot++) if (take(slot, true)) return;
    }

    private boolean take(int slot, boolean handFirst) {
        if (!hand.take(vessel.slots().getStackInSlot(slot), handFirst)) return false;
        vessel.slots().setStackInSlot(slot, ItemStack.EMPTY);
        hand.playCollect();
        return true;
    }

    /** A container is emptied completely, or not at all. */
    private boolean pourIn() {
        FluidStack fluid = FluidContainers.contentsOf(hand.held());
        if (fluid.isEmpty() || vessel.tanks().fill(fluid, FluidAction.SIMULATE) != fluid.getAmount()) return false;
        ItemStack rest = FluidContainers.drain(hand.held(), fluid.getAmount()).orElse(null);
        if (rest == null) return false;
        vessel.tanks().fill(fluid, FluidAction.EXECUTE);
        hand.replaceOne(rest);
        return true;
    }

    /** Anything can go in by hand, whether there is a recipe for it or not. */
    private boolean putIn() {
        ItemStack held = hand.held();
        if (held.isEmpty()) return false;
        for (int slot = 0; slot < VesselBlockEntity.INPUTS; slot++) {
            ItemStack rest = vessel.slots().insertItem(slot, held.copy(), false);
            if (rest.getCount() == held.getCount()) continue;
            held.setCount(rest.getCount());
            return true;
        }
        return false;
    }
}
