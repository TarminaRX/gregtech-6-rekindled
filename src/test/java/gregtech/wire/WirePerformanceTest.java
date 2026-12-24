package gregtech.wire;

import com.sun.management.ThreadMXBean;
import gregtech.GregTech;
import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.pipe.ConnectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How much 500 connected wires cost. The limits are generous, because the machine that runs this may be busy. */
@ExtendWith(EphemeralTestServerProvider.class)
class WirePerformanceTest {
    private static final int WIRES = 500;
    private static final int WIDTH = 10;
    private static final int LAYERS = WIRES / (WIDTH * WIDTH);
    private static final int SOURCES = 5;
    private static final int CONSUMERS = 10;
    private static final long VOLTAGE = 4096;
    /** One for every motor. */
    private static final long PACKETS = CONSUMERS / SOURCES;
    private static final int TICKS = 5_000;
    private static final double MAXIMUM_MILLISECONDS_PER_TICK = 0.5;
    private static final long MAXIMUM_BYTES_PER_TICK = 256;

    /** One wire after the other, back and forth in layers. */
    @Test
    void aLongLine(MinecraftServer server) {
        measure(server, "in a line", false);
    }

    /** Every wire touches all of its neighbours, so there are hundreds of loops. */
    @Test
    void aBlockFullOfLoops(MinecraftServer server) {
        measure(server, "in a block", true);
    }

    private static void measure(MinecraftServer server, String shape, boolean loops) {
        ElectricSite.on(server, site -> {
            List<BlockPos> path = path(site);
            for (int i = 0; i < WIRES; i++) {
                List<Direction> open = new ArrayList<>();
                for (Direction side : Direction.values()) {
                    int neighbour = path.indexOf(path.get(i).relative(side));
                    if (neighbour >= 0 && (loops || Math.abs(neighbour - i) == 1)) open.add(side);
                }
                site.wire(path.get(i), "wire_gt16/superconductor", open.toArray(Direction[]::new));
            }
            List<ElectricConverterBlockEntity> motors = new ArrayList<>();
            List<EnergyReceiver> entries = new ArrayList<>();
            int top = WIRES - WIDTH * WIDTH;
            for (int i = 0; i < CONSUMERS; i++) {
                BlockPos wire = path.get(top + i * WIDTH + i);
                open(site, wire, Direction.UP);
                motors.add(site.machine(wire.above(), "motor/electric/ev", Direction.UP, ElectricConverterBlockEntity.class));
            }
            for (int i = 0; i < SOURCES; i++) {
                BlockPos wire = path.get(i * WIDTH + i);
                open(site, wire, Direction.DOWN);
                entries.add(site.receiver(wire, Direction.DOWN));
            }
            ElectricConverterBlockEntity[] machines = motors.toArray(ElectricConverterBlockEntity[]::new);

            run(site, entries, machines, TICKS);
            assertTrue(motors.stream().allMatch(motor -> motor.process().isActive()), "All of them run");
            long busy = run(site, entries, machines, TICKS);
            long bytesPerTick = bytesPerTick(site, entries, machines);
            // Nobody empties the motors, so nothing gets anywhere.
            long idle = run(site, entries, new ElectricConverterBlockEntity[0], TICKS);

            // What it would be without remembering the way.
            WireBlockEntity last = (WireBlockEntity) site.site().level.getBlockEntity(path.getLast());
            long walking = 0;
            int walks = 200;
            for (int i = 0; i < walks; i++) {
                last.onLoad();
                long start = System.nanoTime();
                sendFromAll(entries);
                walking += System.nanoTime() - start;
            }
            GregTech.LOGGER.info("{} wires {} with {} sources and {} consumers: {} µs per tick at work, {} µs with nothing to do, "
                            + "{} µs if the way has to be found first, {} bytes per tick", WIRES, shape, SOURCES, CONSUMERS,
                    microseconds(busy, TICKS), microseconds(idle, TICKS), microseconds(walking, walks), bytesPerTick);
            assertTrue(busy / 1e6 / TICKS < MAXIMUM_MILLISECONDS_PER_TICK, busy / 1e6 / TICKS + " ms");
            assertTrue(bytesPerTick <= MAXIMUM_BYTES_PER_TICK, bytesPerTick + " bytes");
        });
    }

    /** @return the nanoseconds that the wires took, without those of the machines */
    private static long run(ElectricSite site, List<EnergyReceiver> entries, ElectricConverterBlockEntity[] motors, int ticks) {
        long time = 0;
        for (int i = 0; i < ticks; i++) {
            site.tick(motors);
            long start = System.nanoTime();
            long used = sendFromAll(entries);
            time += System.nanoTime() - start;
            if (motors.length > 0) assertEquals(PACKETS * SOURCES, used);
        }
        return time;
    }

    /** What the wires leave behind for the garbage collector, without the machines. */
    private static long bytesPerTick(ElectricSite site, List<EnergyReceiver> entries, ElectricConverterBlockEntity[] motors) {
        ThreadMXBean thread = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        int ticks = 1_000;
        long bytes = 0;
        for (int i = 0; i < ticks; i++) {
            site.tick(motors);
            long before = thread.getCurrentThreadAllocatedBytes();
            sendFromAll(entries);
            bytes += thread.getCurrentThreadAllocatedBytes() - before;
        }
        return bytes / ticks;
    }

    private static long sendFromAll(List<EnergyReceiver> entries) {
        long used = 0;
        for (int i = 0; i < entries.size(); i++) used += entries.get(i).insert(EnergyType.ELECTRICITY, VOLTAGE, PACKETS, false);
        return used;
    }

    private static String microseconds(long nanoseconds, int times) {
        return String.format("%.2f", nanoseconds / 1e3 / times);
    }

    private static void open(ElectricSite site, BlockPos pos, Direction side) {
        BlockState state = ConnectorBlock.withConnection(site.state(pos), side, true);
        site.site().level.setBlock(pos, state, 2);
    }

    private static List<BlockPos> path(ElectricSite site) {
        List<BlockPos> path = new ArrayList<>();
        for (int i = 0; i < WIRES; i++) {
            int layer = i / (WIDTH * WIDTH);
            int inLayer = layer % 2 == 0 ? i % (WIDTH * WIDTH) : WIDTH * WIDTH - 1 - i % (WIDTH * WIDTH);
            int row = inLayer / WIDTH;
            int inRow = row % 2 == 0 ? inLayer % WIDTH : WIDTH - 1 - inLayer % WIDTH;
            path.add(site.center().offset(inRow - WIDTH / 2, layer - LAYERS / 2, row - WIDTH / 2));
        }
        return path;
    }
}
