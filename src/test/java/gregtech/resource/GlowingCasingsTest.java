package gregtech.resource;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTCasings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Casings of glowing materials are as bright in the dark as in daylight, as the original drew them. */
@ExtendWith(EphemeralTestServerProvider.class)
class GlowingCasingsTest {
    @Test
    void glowingMaterialsGetBrightModels(MinecraftServer server) {
        Map<ResourceLocation, String> files = new HashMap<>();
        CasingAssets.addTo(files);
        MaterialCatalog catalog = MaterialCatalog.get();
        JsonObject glowing = model(files, GTCasings.find(catalog.form("casingMachine"), catalog.material("Sunnarium")).orElseThrow().getId());
        assertEquals(15, glowing.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("neoforge_data").get("block_light").getAsInt());
        JsonObject iron = model(files, GTCasings.find(catalog.form("casingMachine"), catalog.material("Iron")).orElseThrow().getId());
        assertFalse(iron.toString().contains("neoforge_data"));
        assertTrue(iron.has("parent"));
    }

    private static JsonObject model(Map<ResourceLocation, String> files, ResourceLocation block) {
        String state = files.get(block.withPath(path -> "blockstates/" + path + ".json"));
        String model = JsonParser.parseString(state).getAsJsonObject().getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString();
        return JsonParser.parseString(files.get(ResourceLocation.parse(model).withPath(path -> "models/" + path + ".json"))).getAsJsonObject();
    }
}
