package gregtech.config;

import gregtech.block.OreBlockTypes;
import gregtech.material.ResourceNames;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The client settings with values other than their defaults. */
@ExtendWith(EphemeralTestServerProvider.class)
class ClientSettingsTest {
    @Test
    void creativeTabsCanShowMore(MinecraftServer server) {
        String ores = ResourceNames.toSnakeCase(OreBlockTypes.all().getFirst().form().name());
        assertEquals(0, CreativeTabSettings.extra("ingot").size());
        assertEquals(0, CreativeTabSettings.extra(ores).size());
        try (Setting.Restore hidden = GTConfig.Client.HIDDEN_MATERIALS.set(true)) {
            assertTrue(CreativeTabSettings.extra("dust").size() > 0);
        }
        int stoneOres = (int) gregtech.registry.GTOreBlocks.all().get(OreBlockTypes.all().getFirst()).keySet().stream()
                .filter(material -> !material.hidden()).count();
        try (Setting.Restore all = GTConfig.Client.ORE_BLOCKS.set(true)) {
            assertTrue(CreativeTabSettings.extra(ores).size() > 10 * stoneOres);
        }
    }
}
