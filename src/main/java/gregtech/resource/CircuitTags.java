package gregtech.resource;

import com.google.gson.JsonArray;
import gregtech.GregTech;
import gregtech.registry.GTTechnology;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/** Most recipes take any circuit that is good enough. The original calls these groups {@code gt:circuit1} and so on. */
final class CircuitTags {
    static final int BEST_TIER = 6;
    /** The circuit of the first tier has the next number. Those of magic, enderium and signalum are in no group. */
    private static final int NUMBER_BEFORE_FIRST = 30300;

    private CircuitTags() {}

    /** @param tier from 0, where any circuit will do, to {@link #BEST_TIER} */
    static ResourceLocation atLeast(int tier) {
        if (tier < 0 || tier > BEST_TIER) throw new IllegalArgumentException("No circuits of tier " + tier);
        return GregTech.id("circuits/at_least_" + tier);
    }

    static void addTo(Map<ResourceLocation, String> files) {
        for (int least = 0; least <= BEST_TIER; least++) {
            JsonArray circuits = new JsonArray();
            // There is no circuit of tier 0, so that group is the same as the one of tier 1.
            for (int tier = Math.max(1, least); tier <= BEST_TIER; tier++) {
                circuits.add(GTTechnology.get(NUMBER_BEFORE_FIRST + tier).getId().toString());
            }
            TagFiles.add(files, "tags/item/", atLeast(least), circuits);
        }
    }
}
