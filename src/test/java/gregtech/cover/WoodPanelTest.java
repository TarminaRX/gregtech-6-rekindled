package gregtech.cover;

import gregtech.registry.GTCovers;
import gregtech.registry.GTWoods;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class WoodPanelTest {
    @Test
    void everyPanelIsACoverThatLooksLikeItsPlanks(MinecraftServer server) {
        assertEquals(23, GTWoods.panels().size());
        GTWoods.panels().values().forEach(panel -> {
            Cover cover = GTCovers.find(panel.item().toStack());
            assertTrue(cover instanceof WoodPanelCover && cover.isDecorative(), panel.toString());
            assertEquals(CoverPicture.plain(panel.texture()), cover.surface(0).getFirst());
        });
    }
}
