package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ToolAndAnvilAssetsTest {

    @Test
    void everyToolPartHasItsTextures(MinecraftServer server) {
        assertTexturesExist(ToolAssets.create());
    }

    @Test
    void everyCasingHasItsTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        CasingAssets.addTo(files);
        assertTexturesExist(files);
    }

    @Test
    void everyAnvilHasItsTextureAndModel(MinecraftServer server) {
        Map<ResourceLocation, String> files = AnvilAssets.create();
        assertTexturesExist(files);
        files.forEach((file, content) -> {
            if (!file.getPath().startsWith("blockstates/")) return;
            JsonObject variants = JsonParser.parseString(content).getAsJsonObject().getAsJsonObject("variants");
            assertEquals(4, variants.size());
            for (Map.Entry<String, JsonElement> variant : variants.entrySet()) {
                ResourceLocation model = ResourceLocation.parse(variant.getValue().getAsJsonObject().get("model").getAsString());
                assertNotNull(files.get(model.withPath(path -> "models/" + path + ".json")), model.toString());
            }
        });
    }

    @Test
    void mortarsAndClaywareHaveTheirModelsAndTextures(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        MortarAssets.addTo(files);
        assertEquals(2 * 5, files.size());
        files.values().forEach(content -> assertTrue(content.contains("gregtech:block/mortar")));

        Map<ResourceLocation, String> models = new HashMap<>();
        for (String model : List.of("block/mortar", "item/clay_bowl", "item/ceramic_bowl")) {
            models.put(GregTech.id(model), readModel(model));
        }
        assertTexturesExist(models);
    }

    private static String readModel(String name) {
        try (InputStream stream = ToolAndAnvilAssetsTest.class.getResourceAsStream("/assets/gregtech/models/" + name + ".json")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void assertTexturesExist(Map<ResourceLocation, String> files) {
        assertFalse(files.isEmpty());
        Set<String> missing = new TreeSet<>();
        files.values().forEach(content -> {
            JsonObject textures = JsonParser.parseString(content).getAsJsonObject().getAsJsonObject("textures");
            if (textures == null) return;
            textures.entrySet().stream()
                    .map(entry -> entry.getValue().getAsString())
                    .filter(texture -> !texture.startsWith("#"))
                    .map(ResourceLocation::parse)
                    .map(texture -> "/assets/" + texture.getNamespace() + "/textures/" + texture.getPath() + ".png")
                    .filter(path -> ToolAndAnvilAssetsTest.class.getResource(path) == null)
                    .forEach(missing::add);
        });
        assertEquals(Set.of(), missing);
    }
}
