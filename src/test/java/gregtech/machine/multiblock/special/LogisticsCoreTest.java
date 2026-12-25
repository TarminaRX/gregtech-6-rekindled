package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.process.LogisticsCoreProcess.Processors;
import gregtech.machine.multiblock.special.LogisticsCoreBlockEntity.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LogisticsCoreTest {
    private static final int CORE = 17997;
    private static final int STEEL = 18008;

    private static LogisticsCoreBlockEntity build(MultiblockSite site, Direction front) {
        return site.build(CORE, site.center().relative(front, 2), front, LogisticsCoreBlockEntity.class);
    }

    /** Fills the 27 places inside. The rest of them gets steel, which does nothing. */
    private static void fill(MultiblockSite site, LogisticsCoreBlockEntity core, int... processors) {
        int next = 0;
        for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-1, -1, -1), site.center().offset(1, 1, 1))) {
            site.put(pos.immutable(), next < processors.length ? processors[next++] : STEEL);
        }
        core.formation().check();
    }

    /** The game does this itself, but not on the test server. */
    private static void tick(MultiblockSite site, LogisticsCoreBlockEntity core, int gameTime) {
        ((ServerLevelData) site.level().getLevelData()).setGameTime(gameTime);
        site.site().tick(1, core);
    }

    private static long power(MultiblockSite site, long voltage, long packets) {
        return site.energy(site.center().offset(2, 2, 0), Direction.EAST).insert(EnergyType.ELECTRICITY, voltage, packets, false);
    }

    @Test
    void facesAllDirectionsAndCountsItsProcessors(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (Direction front : Direction.values()) {
                site.clear();
                var core = build(site, front);
                assertFalse(core.formation().isFormed(), "There is only steel inside");
                fill(site, core, IntStream.generate(() -> 18200).limit(27).toArray());
                assertTrue(core.formation().isFormed(), front.toString());
                assertEquals(new Processors(27, 27, 27, 27), core.processors());
                fill(site, core, 18201, 18201, 18202, 18203, 18204);
                assertTrue(core.formation().isFormed());
                assertEquals(new Processors(8, 4, 4, 4), core.processors());
                fill(site, core, 18201, 18202, 18203);
                assertFalse(core.formation().isFormed(), "It needs all four kinds");
                assertEquals(new Processors(4, 4, 4, 0), core.processors());
                fill(site, core, 18200);
                assertTrue(core.formation().isFormed(), "This one is of every kind");
            }
        });
    }

    @Test
    void usesPowerAndShowsWhatIsBusy(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var core = build(site, Direction.NORTH);
            fill(site, core, 18201, 18202, 18203, 18204);
            Direction side = Direction.EAST;
            assertNull(site.energy(site.center().east(2), side), "Glass takes no electricity");
            assertTrue(site.energy(core.getBlockPos(), Direction.NORTH).takes(EnergyType.ELECTRICITY));

            tick(site, core, 20);
            assertEquals(0, core.display(Kind.CONTROL, 15));
            assertEquals(1, power(site, 255, 1), "Too weak");
            assertEquals(0, core.process().energy());
            assertEquals(3, power(site, 512, 3));
            tick(site, core, 21);
            assertEquals(1_536 - 36, core.process().energy());
            assertEquals(0, core.display(Kind.CONTROL, 15), "It only looks once in a second");
            tick(site, core, 40);
            assertEquals(1_536 - 72, core.process().energy());
            // Only its own walls are in reach, which takes one of four.
            assertEquals(4, core.display(Kind.CONTROL, 15));
            assertEquals(3, core.display(Kind.CONTROL, 10));
            for (Kind kind : List.of(Kind.LOGIC, Kind.STORAGE, Kind.CONVERSION)) assertEquals(0, core.display(kind, 15));

            // It takes energy until it has more than 128 + 4 * 256 * 4.
            assertEquals(6, power(site, 512, 6));
            assertEquals(0, power(site, 512, 1));
            assertTrue(site.energy(site.center().offset(2, 2, 0), side).takes(EnergyType.ELECTRICITY));

            core = (LogisticsCoreBlockEntity) site.reload(core.getBlockPos());
            assertEquals(1_464 + 3_072, core.process().energy());
            assertEquals(4, core.display(Kind.CONTROL, 15));

            // Without enough energy it stops, but goes on using what is left.
            int time = 41;
            while (core.process().energy() >= 128 + 4 * 64 * 4) tick(site, core, time++);
            while (time % 20 != 0) tick(site, core, time++);
            tick(site, core, time++);
            assertEquals(0, core.display(Kind.CONTROL, 15));
            for (int i = 0; i < 40; i++) tick(site, core, time++);
            assertEquals(0, core.process().energy());
        });
    }

    @Test
    void aClickTellsAboutItAndTooMuchPowerDestroysIt(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            var core = build(site, Direction.UP);
            fill(site, core, 18200);
            power(site, 512, 1);
            BlockPos pos = core.getBlockPos();
            var player = site.player(ItemStack.EMPTY);
            assertTrue(site.state(pos).useWithoutItem(site.level(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)).consumesAction());
            assertEquals(List.of("Power: 512 EU", "Consumption: 24 EU/t, plus more per moved Item/Fluid", "1 Logic Processors",
                    "1 Control Processors (Range: 3m, Cubic AoE)", "1 Storage Processors (Note: For now useless)", "1 Conversion Processors"), site.messages());
            assertEquals(0, power(site, 1_025, 1), "It is full, so nothing happens");
            for (int time = 1; time < 10; time++) tick(site, core, time);
            assertEquals(1, power(site, 1_025, 1));
            assertTrue(site.level().isEmptyBlock(pos));
        });
    }
}
