package gregtech.machine.steam;

import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Where engines and turbines leave their used steam. */
public final class Exhaust {
    private Exhaust() {}

    /** Flows into the first tanks on the four sides that take it. The rest is lost. */
    public static void release(Level level, BlockPos pos, Direction facing, long distilledWater) {
        int remaining = (int) distilledWater;
        for (Direction side : Direction.values()) {
            if (remaining <= 0) return;
            if (side.getAxis() == facing.getAxis()) continue;
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(side), side.getOpposite());
            if (tank != null) remaining -= tank.fill(new FluidStack(GTFluids.get("ic2distilledwater"), remaining), FluidAction.EXECUTE);
        }
    }
}
