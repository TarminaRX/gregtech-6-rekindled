package gregtech.fluid;

import java.util.Set;

/**
 * One fluid of the original with its exported numbers.
 *
 * @param name           name in the original, such as {@code molten.iron}
 * @param displayName    English name
 * @param ownedByGregTech false for water and lava, which vanilla already has
 * @param temperature    in Kelvin
 * @param density        negative if it is lighter than air
 * @param color          tint of the texture, as RGB
 * @param texture        where the original keeps its texture; null if it is not GregTech's own
 * @param tags           the original's groups that contain it, such as {@code ACID} or {@code POWER_CONDUCTING}
 */
public record FluidDefinition(String name, String displayName, boolean ownedByGregTech, boolean gaseous, int temperature,
                              int density, int viscosity, int luminosity, int color, String texture, Set<String> tags) {

    public FluidDefinition {
        tags = Set.copyOf(tags);
    }

    public boolean is(String tag) {
        return tags.contains(tag);
    }

    /** The path of the identifier here. It ends up in saved worlds, so this rule must not change. */
    public String path() {
        return name.replace('.', '/').replace(' ', '_');
    }
}
