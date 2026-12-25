package gregtech.machine.electric;

import gregtech.cover.Machines;
import gregtech.cover.Switchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Covers switch solar panels off and on, as in the original. */
@ExtendWith(EphemeralTestServerProvider.class)
class SolarPanelSwitchTest {
    @Test
    void aSwitchedOffPanelGivesNothing(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var level = site.site().level;
            site.machine(pos.below(), "motor/electric/lv", Direction.DOWN, BlockEntity.class);
            site.build("solar_panel/germanium", pos.below(), Direction.UP);
            var panel = (SolarPanelBlockEntity) level.getBlockEntity(pos);
            var motor = (ElectricConverterBlockEntity) level.getBlockEntity(pos.below());
            level.setDayTime(6_000);
            level.updateSkyBrightness();
            level.setWeatherParameters(1_000, 0, false, false);

            Switchable cover = Machines.switchOf(panel);
            assertNotNull(cover, "Covers find the switch");
            cover.switchOn(false);
            site.tick(panel);
            assertEquals(0, motor.process().energy());

            // It stays off after loading.
            CompoundTag saved = panel.saveWithoutMetadata(level.registryAccess());
            var loaded = new SolarPanelBlockEntity(pos, panel.getBlockState());
            loaded.loadWithComponents(saved, level.registryAccess());
            assertFalse(loaded.isSwitchedOn());

            cover.switchOn(true);
            assertTrue(panel.isSwitchedOn());
            site.tick(panel);
            assertEquals(16, motor.process().energy());
        });
    }
}
