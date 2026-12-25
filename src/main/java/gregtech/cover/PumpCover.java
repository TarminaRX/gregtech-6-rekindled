package gregtech.cover;

import gregtech.pipe.FluidPipeBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.function.Consumer;

/** Pumps between the block it hangs on and the one in front of it, once per second. */
public final class PumpCover extends MovingCover {
    private static final int INTERVAL = 20;
    private static final int PHASE = 5;
    private static final int WEAKEST = 250;

    private final int amount;

    /** @param tier from 0 for ULV. Each one pumps four times as much */
    public PumpCover(int tier) {
        super("pump");
        amount = WEAKEST << 2 * tier;
    }

    @Override
    protected boolean fits(CoverSide side) {
        return CoverHosts.hasTank(side);
    }

    @Override
    protected void onPlaced(CoverSide side) {
        if (onlyPullsIn(side)) pullIn(side, true);
    }

    @Override
    boolean onlyPullsIn(CoverSide side) {
        return side.host().getBlockState().getBlock() instanceof FluidPipeBlock;
    }

    @Override
    protected void beforeBlock(CoverSide side, long time) {
        if (time % INTERVAL != PHASE || side.isStopped()) return;
        IFluidHandler here = side.tank();
        IFluidHandler there = side.tankInFront();
        if (here == null || there == null) return;
        if (pullsIn(side)) move(there, here);
        else move(here, there);
    }

    /** Several kinds of fluid can take part, one after the other. */
    private void move(IFluidHandler from, IFluidHandler to) {
        int left = amount;
        int moved = 1;
        while (moved > 0 && left > 0) {
            moved = moveOnce(from, to, left);
            left -= moved;
        }
    }

    private static int moveOnce(IFluidHandler from, IFluidHandler to, int most) {
        FluidStack offered = from.drain(most, FluidAction.SIMULATE);
        int taken = offered.isEmpty() ? 0 : to.fill(offered.copy(), FluidAction.EXECUTE);
        if (taken > 0) from.drain(offered.copyWithAmount(taken), FluidAction.EXECUTE);
        return taken;
    }

    @Override
    protected boolean blocksFluidIn(CoverSide side, FluidStack fluid) {
        return !pullsIn(side);
    }

    @Override
    protected boolean blocksFluidOut(CoverSide side, FluidStack fluid) {
        return pullsIn(side);
    }

    @Override
    public void describe(ItemStack stack, Consumer<Component> lines) {
        super.describe(stack, lines);
        lines.accept(line("pump", amount));
        lines.accept(line("no_fluid_blocks"));
        lines.accept(line("cover_controller"));
        lines.accept(line("screwdriver"));
    }
}
