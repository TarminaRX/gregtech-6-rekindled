package gregtech.resource;

import gregtech.GregTech;
import gregtech.config.GTConfig;
import gregtech.config.Setting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** DisableVanillaOres and DisableVanillaLakes decide what the tag of replaced vanilla features holds. */
@ExtendWith(EphemeralTestServerProvider.class)
class VanillaFeatureSettingsTest {
    @Test
    void vanillaOresAndLakesCanComeBack(MinecraftServer server) {
        String removed = removedFeatures();
        assertTrue(removed.contains("minecraft:ore_iron_upper"));
        assertTrue(removed.contains("minecraft:lake_lava_surface"));
        assertTrue(removed.contains("minecraft:ore_granite_upper"));
        try (Setting.Restore ores = GTConfig.Startup.DISABLE_VANILLA_ORES.set(false);
             Setting.Restore lakes = GTConfig.Startup.DISABLE_VANILLA_LAKES.set(false)) {
            String back = removedFeatures();
            assertFalse(back.contains("minecraft:ore_iron_upper"));
            assertFalse(back.contains("minecraft:lake_lava_underground"));
            // Not new rocks: the original had none.
            assertTrue(back.contains("minecraft:ore_granite_upper"));
        }
    }

    private static String removedFeatures() {
        Map<ResourceLocation, String> files = new HashMap<>();
        WorldgenResources.addTo(files);
        return files.get(GregTech.id("tags/worldgen/placed_feature/replaced_vanilla_features.json"));
    }
}
