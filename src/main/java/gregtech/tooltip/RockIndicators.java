package gregtech.tooltip;

import gregtech.material.Material;

import java.util.Set;

/** Rocks on the ground point to the ores below, except those of a few materials that lie around anyway. */
final class RockIndicators {
    /** {@code OreDictListenerItem_Rocks}: meteorites, obsidian, ambrosium, ancient debris and every kind of glowstone. */
    private static final Set<String> POINT_TO_NOTHING = Set.of("MeteoricIron", "Meteorite", "AncientDebris", "Obsidian", "Ambrosium",
            "Glowstone", "GlowstoneCeres", "GlowstoneIo", "GlowstoneEnceladus", "GlowstoneProteus", "GlowstonePluto", "Gloomstone");

    private RockIndicators() {}

    static boolean indicatesNothing(Material material) {
        return POINT_TO_NOTHING.contains(material.name());
    }
}
