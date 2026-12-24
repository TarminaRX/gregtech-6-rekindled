package gregtech.material;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Turns the original mod's CamelCase names into the lowercase names Minecraft requires today.
 *
 * <p>These names end up in saved worlds. Changing the rules breaks them.
 */
public final class ResourceNames {
    private static final Pattern WORD_START =
            Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private ResourceNames() {}

    /** {@code plateDouble} becomes {@code plate_double}, {@code GEM_HORIZONTAL} becomes {@code gem_horizontal}. */
    public static String toSnakeCase(String name) {
        return WORD_START.matcher(name).replaceAll("_").toLowerCase(Locale.ROOT);
    }

    /** The identifier path of an item, such as {@code plate/wrought_iron}. */
    public static String itemPath(MaterialForm form, Material material) {
        return toSnakeCase(form.name()) + "/" + toSnakeCase(material.name());
    }
}
