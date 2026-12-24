package gregtech.resource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Adds entries to tags. A pack has only one file for each tag, so everything in it has to end up there. */
final class TagFiles {
    private TagFiles() {}

    static void add(Map<ResourceLocation, String> files, String folder, ResourceLocation tag, JsonArray entries) {
        JsonObject content = new JsonObject();
        content.add("values", entries);
        files.merge(tag.withPrefix(folder).withSuffix(".json"), content.toString(), (existing, added) -> {
            JsonObject merged = JsonParser.parseString(existing).getAsJsonObject();
            merged.getAsJsonArray("values").addAll(entries);
            return merged.toString();
        });
    }
}
