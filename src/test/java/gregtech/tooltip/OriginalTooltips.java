package gregtech.tooltip;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** The original's tooltips from {@code reference/material-tooltips.json.gz}, with F3+H on. */
final class OriginalTooltips {
    /**
     * @param kind  item, block or fluid
     * @param name  registry name of the item or block, or name of the fluid
     * @param lines without the item's name
     */
    record Tooltip(String kind, String name, String prefix, String material, int amount, List<String> lines,
                   int fuel, boolean beacon, String container) {}

    private static List<Tooltip> all;

    private OriginalTooltips() {}

    static synchronized List<Tooltip> all() {
        if (all == null) all = load();
        return all;
    }

    private static List<Tooltip> load() {
        Path file = Path.of(System.getProperty("gregtech.projectDir"), "reference/material-tooltips.json.gz");
        Gson gson = new Gson();
        List<String> lines = new ArrayList<>();
        List<Tooltip> tooltips = new ArrayList<>();
        try (Reader reader = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8);
             JsonReader json = new JsonReader(reader)) {
            json.beginObject();
            while (json.hasNext()) {
                String key = json.nextName();
                json.beginArray();
                if (key.equals("lines")) {
                    while (json.hasNext()) lines.add(json.nextString());
                } else {
                    while (json.hasNext()) {
                        JsonObject record = gson.fromJson(json, JsonObject.class);
                        List<String> text = new ArrayList<>();
                        record.getAsJsonArray("lines").forEach(line -> text.add(lines.get(line.getAsInt())));
                        String kind = record.get("kind").getAsString();
                        String name = kind.equals("fluid") ? record.get("fluid").getAsString() : record.get(kind).getAsString();
                        tooltips.add(new Tooltip(kind, name, string(record, "prefix"), string(record, "material"),
                                record.has("amount") ? record.get("amount").getAsInt() : 0, List.copyOf(text),
                                record.has("fuel") ? record.get("fuel").getAsInt() : 0,
                                record.has("beacon") && record.get("beacon").getAsBoolean(), string(record, "container")));
                    }
                }
                json.endArray();
            }
            json.endObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(tooltips);
    }

    private static String string(JsonObject record, String key) {
        return record.has(key) ? record.get(key).getAsString() : null;
    }
}
