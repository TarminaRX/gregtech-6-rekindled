package gregtech.pipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.IBlockCapabilityProvider;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pipes next to something that is not a pipe, and pipes in the hands of the game itself. */
@ExtendWith(EphemeralTestServerProvider.class)
class PipeNeighbourTest {
    /** Stands for a machine of any mod. */
    private static final Block MACHINE = Blocks.LODESTONE;

    @Test
    void machinesAreFilledAndNoticedWhenTheyAppear(MinecraftServer server) {
        FluidTank tank = new FluidTank(1000);
        withTankIn(MACHINE, tank, () -> PipeSite.on(server, site -> {
            var level = site.site().level;
            FluidPipeBlockEntity[] row = site.row(2, "medium/bronze");
            BlockPos end = row[1].getBlockPos();
            site.wrench(end, Direction.EAST, new Vec3(1, 0.5, 0.5));
            assertTrue(site.isConnected(end, Direction.EAST));
            PipeSite.fill(row[0], "steam", 900);
            site.tick(5);
            assertEquals(0, tank.getFluidAmount());

            level.setBlockAndUpdate(end.east(), MACHINE.defaultBlockState());
            // Blocks without a block entity have to say so themselves. All others do it automatically.
            level.invalidateCapabilities(end.east());
            for (int tick = 0; tick < 200; tick++) {
                site.tick(1);
                assertEquals(900, FluidPipeTest.total(row) + tank.getFluidAmount());
            }
            assertEquals(900, tank.getFluidAmount());

            level.removeBlock(end.east(), false);
            level.invalidateCapabilities(end.east());
            PipeSite.fill(row[0], "steam", 500);
            site.tick(20);
            assertEquals(500, FluidPipeTest.total(row));
        }));
    }

    /** A pipe can only be connected to a block that has a tank on that side. */
    @Test
    void connectsToMachinesWithTanks(MinecraftServer server) {
        withTankIn(MACHINE, new FluidTank(1000), () -> PipeSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center(), MACHINE.defaultBlockState());
            site.use(PipeSite.item("tiny/copper"), site.center(), Direction.UP, new Vec3(0.5, 1, 0.5));
            assertTrue(site.isConnected(site.center().above(), Direction.DOWN));
        }));
        PipeSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center(), MACHINE.defaultBlockState());
            site.use(PipeSite.item("tiny/copper"), site.center(), Direction.UP, new Vec3(0.5, 1, 0.5));
            assertFalse(site.isConnected(site.center().above(), Direction.DOWN));
        });
    }

    /** Nothing here calls the pipes directly: the game loads them in one tick and runs them from the next one on. */
    @Test
    void theGameTicksPipesThatPlayersBuild(MinecraftServer server) {
        PipeSite.on(server, site -> {
            var level = site.site().level;
            level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            site.use(PipeSite.item("medium/bronze"), site.center().below(), Direction.UP, new Vec3(0.5, 1, 0.5));
            site.use(PipeSite.item("medium/bronze"), site.center(), Direction.EAST, new Vec3(1, 0.5, 0.5));
            FluidPipeBlockEntity first = site.pipe(site.center());
            FluidPipeBlockEntity second = site.pipe(site.center().east());
            PipeSite.fill(first, "steam", 800);
            for (int tick = 0; tick < 3; tick++) {
                EventHooks.fireLevelTickPre(level, () -> true);
                level.tick(() -> true);
            }
            assertTrue(second.amountIn(0) > 0);
            assertEquals(800, FluidPipeTest.total(first, second));
        });
    }

    /** The game only lets mods add tanks to blocks at startup, and none of its own blocks has a plain one. */
    @SuppressWarnings("unchecked")
    private static void withTankIn(Block block, IFluidHandler tank, Runnable test) {
        try {
            Field field = BlockCapability.class.getDeclaredField("providers");
            field.setAccessible(true);
            var providers = (Map<Block, List<IBlockCapabilityProvider<IFluidHandler, Direction>>>) field.get(Capabilities.FluidHandler.BLOCK);
            providers.put(block, List.of((level, pos, state, blockEntity, side) -> tank));
            try {
                test.run();
            } finally {
                providers.remove(block);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot add a tank", e);
        }
    }
}
