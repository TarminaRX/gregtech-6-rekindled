package gregtech.cover;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.multiblock.power.LargeConverterBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.registry.GTTools;
import gregtech.registry.LargePowerMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers that tell what machines do, on real machines. */
@ExtendWith(EphemeralTestServerProvider.class)
class SensorCoversTest {
    private static BasicMachineBlockEntity oven(CoverSite site) {
        site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
        return (BasicMachineBlockEntity) site.place(site.center(), "oven/steel");
    }

    private static void run(CoverSite site, BasicMachineBlockEntity oven, long time, boolean hasEnergy) {
        site.tick(time, 1);
        if (hasEnergy) oven.energyReceiver(Direction.DOWN).insert(EnergyType.HEAT, 32, 1, false);
        site.site().tick(1, oven);
        CoverTicker.tickAfterBlocks(site.site().level, time);
    }

    private static int signal(CoverSite site, Direction side) {
        return site.site().level.getSignal(site.center(), side.getOpposite());
    }

    @Test
    void detectorsAnswerInTheSameTick(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            assertTrue(Covers.install(oven, Direction.UP, CoverSite.item("cover/activity_detector/possible")));
            assertTrue(Covers.install(oven, Direction.EAST, CoverSite.item("cover/activity_detector/running")));
            assertTrue(Covers.install(oven, Direction.SOUTH, CoverSite.item("cover/activity_detector/processing")));
            assertTrue(Covers.install(oven, Direction.NORTH, CoverSite.item("cover/activity_detector/success")));
            for (int time = 0; time < 50; time++) run(site, oven, time, true);
            assertEquals(List.of(0, 15, 0, 0), signals(site), "Hot, but empty");
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 2));
            int successes = 0;
            for (int time = 50; time < 1500; time++) {
                run(site, oven, time, true);
                assertEquals(oven.isWorking() ? 15 : 0, signal(site, Direction.SOUTH));
                assertEquals(oven.couldWork() ? 15 : 0, signal(site, Direction.UP));
                assertEquals(oven.hasSucceeded() ? 15 : 0, signal(site, Direction.NORTH));
                if (oven.hasSucceeded()) successes++;
            }
            assertEquals(2, successes);
        });
    }

    private static List<Integer> signals(CoverSite site) {
        return Stream.of(Direction.UP, Direction.EAST, Direction.SOUTH, Direction.NORTH).map(side -> signal(site, side)).toList();
    }

    @Test
    void progressGrowsUntilItIsFull(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            Covers.install(oven, Direction.UP, CoverSite.item("cover/progress_sensor"));
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF));
            int last = 0;
            boolean wasHalfway = false;
            for (int time = 0; time < 1500 && !oven.hasSucceeded(); time++) {
                run(site, oven, time, true);
                int now = signal(site, Direction.UP);
                assertTrue(now >= last, last + " to " + now);
                assertEquals(Machines.progressOf(oven).steps(15), now);
                wasHalfway |= now == 7;
                last = now;
            }
            assertEquals(15, last);
            assertTrue(wasHalfway);

            // Turned around, and strong.
            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.SCREWDRIVER.get()));
            assertEquals(0, signal(site, Direction.UP));
            run(site, oven, 1500, true);
            assertEquals(15, signal(site, Direction.UP));
            assertEquals(0, site.site().level.getDirectSignal(site.center(), Direction.DOWN));
            site.click(site.center(), Direction.UP, CoverSite.tool(GTTools.WIRE_CUTTER.get()));
            assertEquals(15, site.site().level.getDirectSignal(site.center(), Direction.DOWN));
            assertEquals(List.of("Redstone scales down", "Emits strong Redstone"), site.messages());
        });
    }

    /** The formula of the original, for a few numbers worked out by hand. */
    @Test
    void onlyFullIsFull() {
        assertEquals(0, new Gauge(0, 1000).steps(15));
        assertEquals(1, new Gauge(1, 1000).steps(15));
        assertEquals(7, new Gauge(500, 1000).steps(15));
        assertEquals(14, new Gauge(999, 1000).steps(15));
        assertEquals(15, new Gauge(1000, 1000).steps(15));
        assertEquals(5, new Gauge(500, 1000).steps(10));
        assertEquals(9, new Gauge(999, 1000).steps(10));
        assertEquals(0, new Gauge(5, 0).steps(10));
    }

    @Test
    void displaysAndSensorsReadTheHeatOfABoiler(MinecraftServer server) {
        CoverSite.on(server, site -> {
            String name = BuiltInRegistries.BLOCK.keySet().stream().filter(id -> id.getNamespace().equals("gregtech") && id.getPath().contains("boiler"))
                    .map(id -> id.getPath()).filter(path -> !path.contains("large")).sorted().findFirst().orElseThrow();
            SteamBoilerBlockEntity boiler = (SteamBoilerBlockEntity) site.place(site.center(), name);
            assertTrue(Covers.install(boiler, Direction.EAST, CoverSite.item("cover/energy_display")));
            assertTrue(Covers.install(boiler, Direction.WEST, CoverSite.item("cover/energy_sensor")));
            assertFalse(Covers.canInstall(boiler, Direction.SOUTH, CoverSite.item("cover/activity_detector/possible")));
            boiler.insert(EnergyType.HEAT, boiler.process().capacity() / 2, 1, false);
            CoverTicker.tickAfterBlocks(site.site().level, 0);
            assertEquals(5, Covers.at(boiler, Direction.EAST).design());
            assertEquals(7, signal(site, Direction.WEST));
        });
    }

    @Test
    void aStatusDisplayHasASwitch(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            Covers.install(oven, Direction.UP, CoverSite.item("cover/machine_display"));
            run(site, oven, 0, true);
            CoverSide display = Covers.at(oven, Direction.UP);
            assertEquals(0b1111_1010, display.design(), "All lamps are there. It runs and is on");
            BlockPos pos = site.center();
            site.click(pos, Direction.UP, new Vec3(0.2, 1, 0.9), site.player(ItemStack.EMPTY));
            assertTrue(oven.isSwitchedOn(), "Next to it");
            site.click(pos, Direction.UP, new Vec3(0.8, 1, 0.9), site.player(ItemStack.EMPTY));
            assertFalse(oven.isSwitchedOn());
            site.click(pos, Direction.UP, CoverSite.tool(GTTools.CHISEL.get()));
            site.click(pos, Direction.UP, new Vec3(0.8, 1, 0.1), site.player(ItemStack.EMPTY));
            assertTrue(oven.isSwitchedOn());
            oven.switchOn(false);
            Covers.of(oven).remove(Direction.UP);
            assertTrue(oven.isSwitchedOn());
        });
    }

    @Test
    void aRebootSwitchGivesTenTicksPerMinute(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BasicMachineBlockEntity oven = oven(site);
            Covers.install(oven, Direction.UP, CoverSite.item("cover/reboot_switch/1_minute"));
            int on = 0;
            for (int time = 0; time < 2400; time++) {
                site.tick(time, 1);
                assertEquals(time % 1200 >= 1190, oven.isSwitchedOn(), "Tick " + time);
                if (oven.isSwitchedOn()) on++;
            }
            assertEquals(20, on);
            assertFalse(Covers.canInstall(site.place(site.center().above(3), "drum/bronze"), Direction.UP, CoverSite.item("cover/reboot_switch/5_minutes")));
        });
    }

    /** They were made to be switched, but only covers can do so. */
    @Test
    void redstoneSwitchesALargeTurbine(MinecraftServer server) {
        CoverSite.on(server, site -> {
            String name = LargePowerMachines.steamTurbines().getFirst().getId().getPath();
            LargeConverterBlockEntity turbine = (LargeConverterBlockEntity) site.place(site.center(), name);
            assertTrue(Covers.install(turbine, Direction.UP, CoverSite.item("cover/redstone_switch")));
            assertTrue(turbine.isStopped());
            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            assertFalse(turbine.isStopped());
        });
    }

    /** Nobody may lose track of a machine: everything these covers can hang on keeps on working with all of them. */
    @Test
    void everyMachineCanBeAsked(MinecraftServer server) {
        CoverSite.on(server, site -> {
            int answers = 0;
            for (var block : BuiltInRegistries.BLOCK) {
                if (!CoverHosts.isHost(block) || !(block instanceof net.minecraft.world.level.block.EntityBlock entityBlock)) continue;
                BlockEntity entity = entityBlock.newBlockEntity(site.center(), block.defaultBlockState());
                if (entity == null) continue;
                entity.setLevel(site.site().level);
                MachineStatus status = Machines.statusOf(entity);
                if (status != null) {
                    status.couldWork();
                    answers++;
                }
                Machines.energyOf(entity, Direction.UP);
                Machines.progressOf(entity);
                Machines.switchOf(entity);
            }
            assertTrue(answers > 100, "Only " + answers);
        });
    }
}
