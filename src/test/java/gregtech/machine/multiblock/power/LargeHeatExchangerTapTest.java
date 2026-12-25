package gregtech.machine.multiblock.power;

import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.tank.FittingAccess;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pipes only get the cold fluid out of a large heat exchanger, but a tap also gets the hot one, as in the small one. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargeHeatExchangerTapTest {
    private static final int EXCHANGER = 17197;

    @Test
    void aTapEmptiesTheHotTankOnceTheColdOneIsEmpty(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var exchanger = site.build(EXCHANGER, pos, Direction.DOWN, LargeHeatExchangerBlockEntity.class);
            assertEquals(10_000, site.fill(pos.east(), Direction.EAST, "lava", 10_000));
            assertTrue(site.fluids(pos.east(), Direction.EAST).drain(1000, FluidAction.SIMULATE).isEmpty(), "Pipes get nothing hot");

            IFluidHandler tap = ((FittingAccess) site.site().level.getBlockEntity(pos.east())).fittingFluids(Direction.EAST);
            FluidStack drained = tap.drain(1000, FluidAction.EXECUTE);
            assertEquals(1000, drained.getAmount());
            assertEquals(GTFluids.get("lava"), drained.getFluid());
            assertEquals(9_000, exchanger.process().hotTank().amount());
        });
    }
}
