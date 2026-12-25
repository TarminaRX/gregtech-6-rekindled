package gregtech.resource;

import com.google.gson.JsonParser;
import gregtech.GregTech;
import gregtech.registry.GTRocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@ExtendWith(EphemeralTestServerProvider.class)
class RockAssetsTest {
    @Test
    void everyRockHasModelsAndTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        RockAssets.addTo(files);
        List<ResourceLocation> ids = Stream.concat(
                GTRocks.rocks().values().stream().flatMap(shapes -> shapes.values().stream()),
                GTRocks.rockOres().values().stream()).map(DeferredBlock::getId).toList();
        assertEquals(17 * 16 + 9, ids.size());
        for (ResourceLocation id : ids) {
            for (String folder : List.of("blockstates/", "models/block/", "models/item/")) {
                assertNotNull(files.get(id.withPrefix(folder).withSuffix(".json")), folder + id);
            }
            assertNotNull(RockAssets.class.getResource("/assets/gregtech/textures/block/" + id.getPath() + ".png"), id.toString());
        }
    }

    @Test
    void namesAreThoseOfTheOriginal(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        RockAssets.addTo(files);
        var names = JsonParser.parseString(files.get(GregTech.id("lang/en_us.json"))).getAsJsonObject();
        assertEquals("Black Granite", names.get("block.gregtech.stone.granite_black").getAsString());
        assertEquals("Black Granite Cobblestone", names.get("block.gregtech.cobblestone.granite_black").getAsString());
        assertEquals("Mossy Marble Cobblestone", names.get("block.gregtech.mossy_cobblestone.marble").getAsString());
        assertEquals("Anthracite Coal", names.get("block.gregtech.rock_ore.coal").getAsString());
    }
}
