package gregtech.material;

import com.google.gson.reflect.TypeToken;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where materials first came from, what their ores are a source of, and what fluids are worth, as the original's
 * tooltips say. Read from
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

    /**
     * What a fluid stands for in tooltips.
     *
     * @param litresPerUnit how much of the fluid makes one {@link MaterialUnits#UNIT} of the material
     */
    public record FluidWorth(String material, long litresPerUnit) {}

    private record Entry(String material, String modId, String modName, List<String> sourceOf, String fluid, Long amount) {}

    private MaterialOrigins() {}

    public static Origin of(Material material) {
        return Holder.ORIGINS.getOrDefault(material.name(), Origin.UNKNOWN);
    }

    /** @param fluid the original's name of the fluid */
    public static Optional<FluidWorth> worthOf(String fluid) {
        return Optional.ofNullable(Holder.FLUIDS.get(fluid));
    }

    private static final class Holder {
        static final Map<String, Origin> ORIGINS = new HashMap<>();
        static final Map<String, FluidWorth> FLUIDS = new HashMap<>();

        static {
            for (Entry entry : ReferenceDataLoader.read("material-origins.json", new TypeToken<List<Entry>>() {})) {
                if (entry.fluid() != null) FLUIDS.put(entry.fluid(), new FluidWorth(entry.material(), entry.amount()));
                else if (entry.material() != null) ORIGINS.put(entry.material(), new Origin(entry.modId(), entry.modName(), entry.sourceOf()));
            }
        }
    }
}
