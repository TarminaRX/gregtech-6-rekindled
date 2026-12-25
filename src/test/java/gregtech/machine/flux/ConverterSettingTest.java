package gregtech.machine.flux;

import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.rotation.ConverterProcess;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What selector covers do to machines that turn one kind of energy into another. */
@ExtendWith(EphemeralTestServerProvider.class)
class ConverterSettingTest {
    private static final class Recorder implements ConverterProcess.Surroundings {
        long size;

        @Override
        public long emit(long size, long packets) {
            this.size = size;
            return packets;
        }

        @Override
        public void overcharge() {}
    }

    /** The lines of the original's {@code doConversion} that have to do with {@code aMode}. */
    @Test
    void everySettingMatchesTheOriginal() {
        for (int setting = 0; setting < 16; setting++) {
            ConverterProcess converter = new ConverterProcess(32, 16, 1, new ConverterProcess.Rules(true, true, false));
            converter.limit(setting);
            long energy = 0;
            for (int tick = 0; tick < 50; tick++) {
                Recorder recorder = new Recorder();
                if (energy < 64) energy += 48;
                converter.insert(48, 1, false, recorder);
                long output = energy * 16 / 32;
                if (setting > 0) output = Math.min(output, 32 * (16 - setting) / 16);
                output = output < 8 ? 0 : Math.min(output, 32);
                converter.tick(recorder);
                energy = Math.max(0, energy - Math.ceilDiv(64 * (16 - setting), 16));
                assertEquals(output, recorder.size, "Setting " + setting);
                assertEquals(energy, converter.energy());
            }
        }
    }

    @Test
    void onlySomeCanBeSet(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var heater = site.machine(site.center(), "flux_heater/lead", Direction.EAST, ElectricConverterBlockEntity.class);
            assertTrue(heater.isAdjustable());
            heater.adjust(5);
            var loaded = new ElectricConverterBlockEntity(site.center(), heater.getBlockState());
            loaded.loadWithComponents(heater.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertEquals(5, loaded.setting());
            assertFalse(site.machine(site.center(), "flux_cooler/lead", Direction.EAST, ElectricConverterBlockEntity.class).isAdjustable());
            assertFalse(site.machine(site.center(), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class).isAdjustable());
        });
    }
}
