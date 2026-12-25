package gregtech.material;

import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where materials first came from, and what their ores are a source of, as the original's tooltips say. Read from
 * {@code reference/material-origins.json}.
 */
public final class MaterialOrigins {
    /** The original's own id for vanilla Minecraft. */
    public static final String MINECRAFT = "minecraft";
    /** The original's id for materials that its API brings along. */
    public static final String GREG_API = "gregapi";

    /**
     * @param modId    the original's id of the mod, or null if it does not know
     * @param sourceOf names of the materials that its ores give, in the original's order
     */
    public record Origin(String modId, String modName, List<String> sourceOf) {
        static final Origin UNKNOWN = new Origin(null, null, List.of());

        public Origin {
            sourceOf = sourceOf == null ? List.of() : List.copyOf(sourceOf);
        }
    }

    private record Entry(String material, String modId, String modName, List<String> sourceOf) {}

    private MaterialOrigins() {}

    public static Origin of(Material material) {
        return Holder.ORIGINS.getOrDefault(material.name(), Origin.UNKNOWN);
    }

    private static final class Holder {
        static final Map<String, Origin> ORIGINS = load();

        private static Map<String, Origin> load() {
            Map<String, Origin> origins = new HashMap<>();
            for (Entry entry : ReferenceDataLoader.read("material-origins.json", new TypeToken<List<Entry>>() {})) {
                if (entry.material() != null) origins.put(entry.material(), new Origin(entry.modId(), entry.modName(), entry.sourceOf()));
            }
            return Map.copyOf(origins);
        }
    }
}
