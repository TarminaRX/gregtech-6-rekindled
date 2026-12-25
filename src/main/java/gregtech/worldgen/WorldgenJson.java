package gregtech.worldgen;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import gregtech.config.WorldgenSettings;

/** Reads the export of the original's world generation as the settings change it. Everything that reads {@code worldgen.json} goes through here. */
public final class WorldgenJson {
    private static final Gson GSON = new Gson();
    private static JsonObject applied;

    private WorldgenJson() {}

    public static <T> T read(TypeToken<T> type) {
        return GSON.fromJson(tree(), type);
    }

    private static synchronized JsonObject tree() {
        if (applied == null) applied = WorldgenSettings.get().apply();
        return applied;
    }
}
