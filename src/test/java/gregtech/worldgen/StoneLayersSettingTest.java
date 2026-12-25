package gregtech.worldgen;

import gregtech.config.Setting;
import gregtech.config.WorldgenSettings;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Without layers of rock the overworld runs the original's other list, with large veins. {@code OriginalSamplesTest} compares exactly
 * that list with chunks of the original.
 */
@ExtendWith(EphemeralTestServerProvider.class)
class StoneLayersSettingTest {
    @Test
    void withoutLayersTheOverworldHasVeins(MinecraftServer server) {
        assertEquals("GEN_GT", OreDimension.OVERWORLD.list());
        assertNull(OreDimension.OVERWORLD.veinList());
        try (Setting.Restore off = WorldgenSettings.get().flag("worldgenerator.stonelayers", "Enabled").set(false)) {
            assertFalse(WorldgenSettings.get().stoneLayers());
            assertEquals("GEN_OVERWORLD", OreDimension.OVERWORLD.list());
            assertEquals("ORE_OVERWORLD", OreDimension.OVERWORLD.veinList());
            assertEquals("GEN_NETHER", OreDimension.NETHER.list());
        }
    }

    @Test
    void treesAndDeadLogsTakeTheirSettings(MinecraftServer server) {
        WorldgenSettings settings = WorldgenSettings.get();
        assertTrue(settings.generates("tree.rubber"));
        assertEquals(5, settings.rarity("tree.rubber"));
        try (Setting.Restore off = settings.flag("worldgenerator.tree.rubber", "Enabled").set(false);
             Setting.Restore noDry = settings.flag("worldgenerator.log.dry.dim", "Overworld").set(false);
             Setting.Restore rarer = settings.number("worldgenerator.tree.maple", "Probability").set(50)) {
            assertFalse(settings.generates("tree.rubber"));
            assertFalse(settings.generates("log.dry"));
            assertEquals(50, settings.rarity("tree.maple"));
        }
        assertEquals(List.of(8, 3), List.of(settings.rarity("log.dry"), settings.rarity("log.rotten")));
    }
}
