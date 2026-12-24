package gregtech.machine.rotation;

import com.sun.management.ThreadMXBean;
import gregtech.GregTech;
import gregtech.energy.EnergyType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.management.ManagementFactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How much one line of 300 axles costs. The limits are generous, because the machine that runs this may be busy. */
@ExtendWith(EphemeralTestServerProvider.class)
class AxlePerformanceTest {
    private static final int AXLES = 300;
    private static final int LOWEST_Y = -50;
    private static final int WARM_UP_TICKS = 20_000;
    private static final int TICKS = 20_000;
    private static final double MAXIMUM_MILLISECONDS_PER_TICK = 0.5;
    private static final long MAXIMUM_BYTES_PER_AXLE = 32;

    /** They stand upright, so that all of them are in one chunk. */
    @Test
    void hundredsOfTurningAxlesAreCheap(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos start = site.center().atY(LOWEST_Y);
            AxleBlockEntity[] axles = site.row(start, Direction.UP, AXLES, "medium/bronze");
            RotationEngineBlockEntity engine = site.machine(start.above(AXLES), "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            try {
                run(axles, engine, WARM_UP_TICKS);
                ThreadMXBean thread = (ThreadMXBean) ManagementFactory.getThreadMXBean();
                long bytes = thread.getCurrentThreadAllocatedBytes();
                long time = System.nanoTime();
                run(axles, engine, TICKS);
                double milliseconds = (System.nanoTime() - time) / 1e6 / TICKS;
                long bytesPerAxle = (thread.getCurrentThreadAllocatedBytes() - bytes) / TICKS / AXLES;

                GregTech.LOGGER.info("{} turning axles in a row: {} ms per tick, {} bytes per axle and tick",
                        AXLES, String.format("%.4f", milliseconds), bytesPerAxle);
                assertEquals(32, axles[AXLES - 1].energyLastTick());
                assertTrue(milliseconds < MAXIMUM_MILLISECONDS_PER_TICK, milliseconds + " ms");
                assertTrue(bytesPerAxle <= MAXIMUM_BYTES_PER_AXLE, bytesPerAxle + " bytes");
            } finally {
                for (int i = 0; i <= AXLES; i++) site.site().level.setBlock(start.above(i), Blocks.AIR.defaultBlockState(), 2);
            }
        });
    }

    private static void run(AxleBlockEntity[] axles, RotationEngineBlockEntity engine, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            axles[0].energyReceiver(Direction.DOWN).insert(EnergyType.ROTATION, 32, 1, false);
            for (AxleBlockEntity axle : axles) axle.tick();
            engine.tick();
        }
    }
}
