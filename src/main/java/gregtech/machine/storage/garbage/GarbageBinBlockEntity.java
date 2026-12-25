package gregtech.machine.storage.garbage;

import gregtech.machine.AutomationAccess;
import gregtech.machine.storage.ContainerBlockEntity;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Nine slots that are emptied into the {@link EnderGarbage}, and an opening for any fluid. */
public final class GarbageBinBlockEntity extends ContainerBlockEntity implements FittingAccess {
    private static final int SLOTS = 9;
    private static final int TICKS_BETWEEN_ROUNDS = 100;
    private static final int TIME_OF_ROUND = 50;

    /** A hole that never fills up. */
    private final IFluidHandler hole = new IFluidHandler() {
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
            if (resource.isEmpty() || isStopped()) return 0;
            if (action.execute() && level instanceof ServerLevel serverLevel) EnderGarbage.of(serverLevel).add(resource);
            return resource.getAmount();
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maximum, FluidAction action) {
            return FluidStack.EMPTY;
        }
    };
    private final IItemHandler automation = new AutomationAccess(inventory(), (slot, stack) -> true, slot -> false);
    private long ticks;
    private boolean isInHurry;

    public GarbageBinBlockEntity(BlockPos pos, BlockState state) {
        super(GTStorage.GARBAGE_BIN_ENTITY.get(), pos, state, SLOTS);
    }

    @Override
    public IItemHandler automationAccess(@Nullable Direction side) {
        return automation;
    }

    public IFluidHandler fluidAccess(@Nullable Direction side) {
        return hole;
    }

    /** Funnels only fit on top. */
    @Override
    public @Nullable IFluidHandler fittingFluids(Direction side) {
        return side == Direction.UP ? hole : null;
    }

    private boolean isStopped() {
        return level.hasNeighborSignal(worldPosition);
    }

    void hurry() {
        isInHurry = true;
    }

    void tick() {
        if ((ticks++ % TICKS_BETWEEN_ROUNDS == TIME_OF_ROUND || isInHurry) && !isStopped()) throwAway();
        isInHurry = false;
    }

    void throwAway() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (inventory().getStackInSlot(slot).isEmpty()) continue;
            EnderGarbage.of(serverLevel).add(inventory().getStackInSlot(slot));
            inventory().setStackInSlot(slot, ItemStack.EMPTY);
        }
    }
}
