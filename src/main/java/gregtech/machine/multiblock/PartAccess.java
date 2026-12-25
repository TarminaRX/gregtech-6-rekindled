package gregtech.machine.multiblock;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.PartRole.Port;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The way from a side of a part into its machine.
 *
 * <p>Pipes keep what they get from here for a long time, but a machine can fall apart or be unloaded at any moment. So all
 * of these look again before they do anything.
 */
final class PartAccess {
    private PartAccess() {}

    private static boolean hasAny(MultiblockPartBlockEntity part, Port one, Port other) {
        return part.role().allows(one) || part.role().allows(other);
    }

    static @Nullable IItemHandler items(MultiblockPartBlockEntity part, @Nullable Direction side) {
        MultiblockMain main = hasAny(part, Port.ITEM_IN, Port.ITEM_OUT) ? part.formedMain() : null;
        IItemHandler items = main == null ? null : main.partItems(part.getBlockPos(), side);
        return items == null ? null : new Items(part, main, items);
    }

    static @Nullable IFluidHandler fluids(MultiblockPartBlockEntity part, @Nullable Direction side) {
        MultiblockMain main = hasAny(part, Port.FLUID_IN, Port.FLUID_OUT) ? part.formedMain() : null;
        return main == null || main.partFluids(part.getBlockPos(), side) == null ? null : new Fluids(part, side);
    }

    static @Nullable EnergyReceiver energy(MultiblockPartBlockEntity part, @Nullable Direction side) {
        MultiblockMain main = hasAny(part, Port.ENERGY_IN, Port.ENERGY_OUT) ? part.formedMain() : null;
        if (main == null || side == null) return null;
        boolean takes = part.role().allows(Port.ENERGY_IN) && main.partEnergy(part.getBlockPos(), side) != null;
        return takes || part.role().allows(Port.ENERGY_OUT) ? new Energy(part, side) : null;
    }

    private record Items(MultiblockPartBlockEntity part, MultiblockMain main, IItemHandler items) implements IItemHandler {
        private boolean allows(Port port) {
            return part.role().allows(port) && part.formedMain() == main;
        }

        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return part.formedMain() == main ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return allows(Port.ITEM_IN) ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return allows(Port.ITEM_OUT) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return allows(Port.ITEM_IN) && items.isItemValid(slot, stack);
        }
    }

    /** Asks the machine every time, because what it gives away first depends on the time. */
    private record Fluids(MultiblockPartBlockEntity part, @Nullable Direction side) implements IFluidHandler {
        private @Nullable IFluidHandler tanks() {
            MultiblockMain main = part.formedMain();
            return main == null ? null : main.partFluids(part.getBlockPos(), side);
        }

        private @Nullable IFluidHandler tanks(Port port) {
            return part.role().allows(port) ? tanks() : null;
        }

        @Override
        public int getTanks() {
            IFluidHandler tanks = tanks();
            return tanks == null ? 0 : tanks.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler tanks = tanks();
            return tanks == null ? FluidStack.EMPTY : tanks.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler tanks = tanks();
            return tanks == null ? 0 : tanks.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler tanks = tanks(Port.FLUID_IN);
            return tanks != null && tanks.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler tanks = tanks(Port.FLUID_IN);
            return tanks == null ? 0 : tanks.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler tanks = tanks(Port.FLUID_OUT);
            return tanks == null ? FluidStack.EMPTY : tanks.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            IFluidHandler tanks = tanks(Port.FLUID_OUT);
            return tanks == null ? FluidStack.EMPTY : tanks.drain(maximum, action);
        }
    }

    private record Energy(MultiblockPartBlockEntity part, Direction side) implements EnergyReceiver {
        private @Nullable EnergyReceiver receiver() {
            MultiblockMain main = part.role().allows(Port.ENERGY_IN) ? part.formedMain() : null;
            return main == null ? null : main.partEnergy(part.getBlockPos(), side);
        }

        @Override
        public long insert(EnergyType type, long packetSize, long packets, boolean simulate) {
            EnergyReceiver receiver = receiver();
            return receiver == null ? 0 : receiver.insert(type, packetSize, packets, simulate);
        }

        /** Wires also have to connect where the machine only gives energy. */
        @Override
        public boolean takes(EnergyType type) {
            EnergyReceiver receiver = receiver();
            if (receiver != null && receiver.takes(type)) return true;
            MultiblockMain main = part.role().allows(Port.ENERGY_OUT) ? part.formedMain() : null;
            return main != null && main.givesEnergy(type, part.getBlockPos(), side);
        }
    }
}
