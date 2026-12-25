package gregtech.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the game would only complain about in the log of a client, for everything that is generated. */
@ExtendWith(EphemeralTestServerProvider.class)
class AllModelsTest {
    private final Map<ResourceLocation, String> files = GeneratedPacks.createFiles(PackType.CLIENT_RESOURCES);
    private final Map<String, Boolean> shipped = new HashMap<>();
    private final Set<String> mistakes = new TreeSet<>();

    @Test
    void everyModelLoads(MinecraftServer server) {
        files.forEach((file, text) -> {
            String path = file.getPath();
            if (path.startsWith("models/")) checkModel(file, JsonParser.parseString(text).getAsJsonObject());
            if (path.startsWith("blockstates/")) checkReferences(file, JsonParser.parseString(text));
        });
        assertTrue(files.size() > 10_000);
        assertEquals(Set.of(), mistakes);
    }

    private void checkModel(ResourceLocation file, JsonObject model) {
        if (model.has("loader") && model.get("loader").getAsString().startsWith(GregTech.MOD_ID) && !model.has("render_type")) {
            mistakes.add(file + " does not say how to draw it");
        }
        if (model.has("elements")) {
            for (JsonElement element : model.getAsJsonArray("elements")) {
                if (element.getAsJsonObject().getAsJsonObject("faces").isEmpty()) mistakes.add(file + " has an element without a side");
            }
        }
        if (model.has("textures")) {
            model.getAsJsonObject("textures").entrySet().forEach(texture -> {
                String name = texture.getValue().getAsString();
                if (!name.startsWith("#")) check(file, name, "textures/", ".png");
            });
        }
        if (model.has("parent")) check(file, model.get("parent").getAsString(), "models/", ".json");
    }

    private void checkReferences(ResourceLocation file, JsonElement json) {
        if (json.isJsonArray()) json.getAsJsonArray().forEach(element -> checkReferences(file, element));
        if (!json.isJsonObject()) return;
        json.getAsJsonObject().entrySet().forEach(entry -> {
            if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) check(file, entry.getValue().getAsString(), "models/", ".json");
            else checkReferences(file, entry.getValue());
        });
    }

    /** Files of the game itself are not there on a server, so nobody looks for them. */
    private void check(ResourceLocation file, String name, String folder, String ending) {
        ResourceLocation id = ResourceLocation.parse(name);
        if (!id.getNamespace().equals(GregTech.MOD_ID)) return;
        ResourceLocation wanted = id.withPath(path -> folder + path + ending);
        if (files.containsKey(wanted)) return;
        String resource = "/assets/" + GregTech.MOD_ID + "/" + wanted.getPath();
        if (!shipped.computeIfAbsent(resource, key -> getClass().getResource(key) != null)) mistakes.add(file + " needs " + wanted);
    }
}
