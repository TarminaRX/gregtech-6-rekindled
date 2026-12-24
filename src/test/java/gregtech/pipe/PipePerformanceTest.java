package gregtech.pipe;

import com.sun.management.ThreadMXBean;
import gregtech.GregTech;
import gregtech.registry.GTFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** How much 500 connected pipes cost. The limits are generous, because the machine that runs this may be busy. */
@ExtendWith(EphemeralTestServerProvider.class)
class PipePerformanceTest {
    private static final int PIPES = 500;
    private static final int WIDTH = 10;
    private static final int WARM_UP_TICKS = 5_000;
    private static final int TICKS = 5_000;
    private static final double MAXIMUM_MILLISECONDS_PER_TICK = 2;
    private static final long MAXIMUM_BYTES_PER_PIPE = 16;

    @Test
    void hundredsOfPipesWithSteamAreCheap(MinecraftServer server) {
        PipeSite.on(server, site -> {
            List<FluidPipeBlockEntity> pipes = buildSnake(site);
            FluidPipeBlockEntity start = pipes.getFirst();
            FluidPipeBlockEntity end = pipes.getLast();
            run(site, start, end, WARM_UP_TICKS);

            ThreadMXBean thread = (ThreadMXBean) ManagementFactory.getThreadMXBean();
            long bytes = thread.getCurrentThreadAllocatedBytes();
            long time = System.nanoTime();
            run(site, start, end, TICKS);
            double milliseconds = (System.nanoTime() - time) / 1e6 / TICKS;
            long bytesPerPipe = (thread.getCurrentThreadAllocatedBytes() - bytes) / TICKS / PIPES;

            long filled = pipes.stream().filter(pipe -> pipe.movedLastTick() > 0).count();
            GregTech.LOGGER.info("{} pipes, {} of them moving steam: {} ms per tick, {} bytes per pipe and tick",
                    PIPES, filled, String.format("%.4f", milliseconds), bytesPerPipe);
            assertTrue(filled > PIPES / 2, filled + " pipes had something to do");
            assertTrue(milliseconds < MAXIMUM_MILLISECONDS_PER_TICK, milliseconds + " ms");
            assertTrue(bytesPerPipe <= MAXIMUM_BYTES_PER_PIPE, bytesPerPipe + " bytes");
        });
    }

    /** Steam goes in at one end and is used up at the other. */
    private static void run(PipeSite site, FluidPipeBlockEntity start, FluidPipeBlockEntity end, int ticks) {
        FluidKind steam = FluidKind.of(new FluidStack(GTFluids.get("steam"), 1));
        for (int i = 0; i < ticks; i++) {
            start.fill(null, steam, 450, true);
            site.tick(1);
            end.drain(steam, 450, true);
        }
    }

    /** One pipe after the other, back and forth in layers of ten by ten. */
    private static List<FluidPipeBlockEntity> buildSnake(PipeSite site) {
        List<BlockPos> path = new ArrayList<>();
        for (int i = 0; i < PIPES; i++) {
            int layer = i / (WIDTH * WIDTH);
            int inLayer = layer % 2 == 0 ? i % (WIDTH * WIDTH) : WIDTH * WIDTH - 1 - i % (WIDTH * WIDTH);
            int row = inLayer / WIDTH;
            int inRow = row % 2 == 0 ? inLayer % WIDTH : WIDTH - 1 - inLayer % WIDTH;
            path.add(site.center().offset(inRow - WIDTH / 2, layer - WIDTH / 4, row - WIDTH / 2));
        }
        List<FluidPipeBlockEntity> pipes = new ArrayList<>();
        for (int i = 0; i < PIPES; i++) {
            List<Direction> connections = new ArrayList<>();
            if (i > 0) connections.add(directionTo(path.get(i), path.get(i - 1)));
            if (i < PIPES - 1) connections.add(directionTo(path.get(i), path.get(i + 1)));
            pipes.add(site.place(path.get(i), "medium/bronze", connections.toArray(Direction[]::new)));
        }
        return pipes;
    }

    private static Direction directionTo(BlockPos from, BlockPos to) {
        BlockPos step = to.subtract(from);
        return Direction.fromDelta(step.getX(), step.getY(), step.getZ());
    }
}
