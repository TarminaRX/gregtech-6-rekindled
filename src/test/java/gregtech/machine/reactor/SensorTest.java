package gregtech.machine.reactor;

import gregtech.machine.sensor.SensorProcess;
import gregtech.machine.sensor.SensorProcess.Mode;
import gregtech.machine.sensor.SensorSettings;
import gregtech.registry.GTReactors;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The geiger counter as a sensor with a display. */
@ExtendWith(EphemeralTestServerProvider.class)
class SensorTest {
    private static SensorProcess sensor(Mode mode, int number) {
        SensorProcess sensor = new SensorProcess();
        sensor.load(new SensorSettings(mode, false, number, 1));
        return sensor;
    }

    private static int signal(Mode mode, int number, long value, long maximum) {
        SensorProcess sensor = sensor(mode, number);
        sensor.measure(value, maximum);
        return sensor.signal();
    }

    @Test
    void everyModeHasItsSignal() {
        assertEquals(0, signal(Mode.DISPLAY, 0, 500, 1_000));
        assertEquals(List.of(0, 1, 8, 15, 15), List.of(signal(Mode.PERCENT, 0, 0, 1_000), signal(Mode.PERCENT, 0, 10, 1_000),
                signal(Mode.PERCENT, 0, 500, 1_000), signal(Mode.PERCENT, 0, 1_000, 1_000), signal(Mode.PERCENT, 0, 5_000, 1_000)));
        assertEquals(List.of(0, 15, 15, 0), List.of(signal(Mode.GREATER, 5, 5, 0), signal(Mode.GREATER, 5, 6, 0), signal(Mode.EQUAL, 5, 5, 0), signal(Mode.EQUAL, 5, 6, 0)));
        assertEquals(List.of(15, 0), List.of(signal(Mode.SMALLER, 5, 4, 0), signal(Mode.SMALLER, 5, 5, 0)));
        assertEquals(List.of(0, 8, 15), List.of(signal(Mode.SCALE, 200, 0, 0), signal(Mode.SCALE, 200, 100, 0), signal(Mode.SCALE, 200, 300, 0)));
        assertEquals(List.of(15, 0, 0, 15), List.of(signal(Mode.FULL, 0, 10, 10), signal(Mode.FULL, 0, 9, 10), signal(Mode.NOT_FULL, 0, 10, 10), signal(Mode.NOT_FULL, 0, 9, 10)));
    }

    @Test
    void theDisplayShowsWhatItMeasures() {
        SensorProcess sensor = sensor(Mode.DISPLAY, 0);
        sensor.measure(12_345, 0);
        assertEquals(List.of("1", "2", "3", "4", "5", "neutron"), sensor.characters("neutron"));
        sensor.toggleHexadecimal();
        assertEquals(List.of("hex", "0x3", "0x0", "0x3", "0x9", "neutron"), sensor.characters("neutron"));
        sensor = sensor(Mode.PERCENT, 0);
        sensor.measure(50, 200);
        assertEquals(List.of("0", "0", "0", "2", "5", "percent"), sensor.characters("neutron"));
        sensor = sensor(Mode.FULL, 0);
        assertEquals(List.of("equal", "1", "0", "0", "percent", "neutron"), sensor.characters("neutron"));
        sensor = sensor(Mode.GREATER, 70);
        sensor.measure(50, 200);
        assertEquals(List.of("greater", "0", "0", "7", "0", "neutron"), sensor.characters("neutron"));
    }

    @Test
    void itCanTakeTheAverage() {
        SensorProcess sensor = sensor(Mode.DISPLAY, 0);
        assertEquals(3, sensor.changeAveraging(2, true) + 1);
        assertEquals(12, sensor.changeAveraging(1, true));
        assertEquals(1, sensor.changeAveraging(0, false));
        assertEquals(2, sensor.changeAveraging(2, true));
        sensor.measure(100, 0);
        assertEquals(50, sensor.displayed());
        sensor.measure(300, 0);
        assertEquals(200, sensor.displayed());
    }

    @Test
    void itMeasuresAReactor(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            ReactorCoreBlockEntity core = site.core(pos, 4, ReactorSite.URANIUM_235, 9202);
            core.process().setCoolant(Coolant.HELIUM, 64_000);
            GeigerSensorBlockEntity sensor = sensor(site, pos.north(), Direction.NORTH);
            site.tick(20, core);
            // 32 on the fuel, and 16 that went into the absorber.
            assertEquals(48, sensor.process().displayed());

            // Percent, of the 2048 that the only fuel bears.
            screwdriver(site, pos.north(), 0.5, 0.2);
            site.tick(1, core);
            assertEquals(Mode.PERCENT, sensor.process().settings().mode());
            assertEquals(2, sensor.process().displayed());
            assertEquals(1, site.site.level.getSignal(pos.north(), Direction.SOUTH));
            assertEquals(1, site.site.level.getSignal(pos.north(), Direction.UP));
            assertEquals(0, site.site.level.getSignal(pos.north(), Direction.NORTH), "Not to the reactor");

            // Greater than 0, then than 100.
            screwdriver(site, pos.north(), 0.5, 0.2);
            site.tick(1, core);
            assertEquals(15, sensor.process().signal());
            // Buttons are on the right as seen from the front, which is in the west here.
            site.click(site.player(ItemStack.EMPTY), pos.north(), Direction.NORTH, 3 / 16.0, 9 / 16.0, 14 / 16.0);
            site.tick(1, core);
            assertEquals(100, sensor.process().displayed());
            assertEquals(0, sensor.process().signal());
            site.click(site.player(ItemStack.EMPTY), pos.north(), Direction.NORTH, 6 / 16.0, 3 / 16.0, 14 / 16.0);
            assertEquals(99, sensor.process().settings().number());

            // It keeps that when it is broken.
            var dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos.north(), true));
            assertEquals(1, dropped.size());
            assertEquals(new SensorSettings(Mode.GREATER, false, 99, 1), dropped.getFirst().getItem().get(GTReactors.SENSOR_SETTINGS));
        });
    }

    @Test
    void toolsTurnAndResetIt(MinecraftServer server) {
        ReactorSite.on(server, site -> {
            BlockPos pos = site.center();
            GeigerSensorBlockEntity sensor = sensor(site, pos, Direction.NORTH);
            site.use(ReactorSite.tool(GTTools.MONKEY_WRENCH.get()), pos, Direction.NORTH, 0.5, 0.95, 0.9);
            assertEquals(Direction.UP, sensor.getBlockState().getValue(GeigerSensorBlock.MEASURED_SIDE));
            assertEquals(Direction.NORTH, sensor.getBlockState().getValue(GeigerSensorBlock.FACING));
            screwdriver(site, pos, 0.5, 0.2);
            screwdriver(site, pos, 0.5, 13 / 16.0);
            assertTrue(sensor.process().settings().hexadecimal());
            // The upper plus button takes the average of 256 more.
            assertEquals(1, screwdriver(site, pos, 3 / 16.0, 9 / 16.0).size());
            assertEquals(257, sensor.process().settings().values());
            site.use(ReactorSite.tool(GTTools.SOFT_HAMMER.get()), pos, Direction.NORTH, 0.5, 0.2, 0.9);
            assertEquals(SensorSettings.DEFAULT, sensor.process().settings());
            site.use(ReactorSite.tool(GTTools.WRENCH.get()), pos, Direction.NORTH, 0.05, 0.5, 0.9);
            assertEquals(Direction.WEST, sensor.getBlockState().getValue(GeigerSensorBlock.FACING));
            assertEquals(Direction.EAST, sensor.getBlockState().getValue(GeigerSensorBlock.MEASURED_SIDE));
            var dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos, true));
            assertNull(dropped.getFirst().getItem().get(GTReactors.SENSOR_SETTINGS), "It stacks with new ones");
            assertFalse(dropped.isEmpty());
        });
    }

    private static List<String> screwdriver(ReactorSite site, BlockPos pos, double x, double y) {
        return site.use(ReactorSite.tool(GTTools.SCREWDRIVER.get()), pos, Direction.NORTH, x, y, 0.9);
    }

    private static GeigerSensorBlockEntity sensor(ReactorSite site, BlockPos pos, Direction front) {
        site.site.level.setBlockAndUpdate(pos, GTReactors.GEIGER_SENSOR.get().defaultBlockState()
                .setValue(GeigerSensorBlock.FACING, front).setValue(GeigerSensorBlock.MEASURED_SIDE, front.getOpposite()));
        GeigerSensorBlockEntity sensor = (GeigerSensorBlockEntity) site.site.level.getBlockEntity(pos);
        sensor.onLoad();
        return sensor;
    }
}
