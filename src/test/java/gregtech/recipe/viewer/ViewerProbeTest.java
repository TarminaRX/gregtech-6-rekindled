package gregtech.recipe.viewer;

import gregtech.GregTech;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(EphemeralTestServerProvider.class)
class ViewerProbeTest {
    @Test
    void probe(MinecraftServer server) {
        Runtime runtime = Runtime.getRuntime();
        System.gc();
        long before = runtime.totalMemory() - runtime.freeMemory();
        long start = System.nanoTime();
        RecipeIndex index = RecipeIndex.build(gregtech.TestLevels.overworld(server), ViewedMaps.all());
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.gc();
        long after = runtime.totalMemory() - runtime.freeMemory();
        for (ViewedMap map : index.maps()) GregTech.LOGGER.info("PROBE {} {}", map.name(), index.count(map));
        GregTech.LOGGER.info("PROBE total {} recipes in {} ms, {} bytes, heap +{} MB, failures {}", index.count(), ms, index.bytes(),
                (after - before) >> 20, index.failures());
    }
}
