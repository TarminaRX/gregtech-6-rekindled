package gregtech.resource;

import gregtech.GregTech;
import net.minecraft.resources.ResourceLocation;

/** Most recipes take any circuit that is good enough. The original calls these groups {@code gt:circuit1} and so on. */
final class CircuitTags {
    static final int BEST_TIER = 6;

    private CircuitTags() {}

    /** @param tier from 0, where any circuit will do, to {@link #BEST_TIER} */
    static ResourceLocation atLeast(int tier) {
        if (tier < 0 || tier > BEST_TIER) throw new IllegalArgumentException("No circuits of tier " + tier);
        return GregTech.id("circuits/at_least_" + tier);
    }
}
