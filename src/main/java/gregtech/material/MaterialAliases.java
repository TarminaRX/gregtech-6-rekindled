package gregtech.material;

import com.google.gson.reflect.TypeToken;

import java.util.List;
import java.util.Set;

/**
 * The other names under which the original registered items of a material, such as "Aluminum" for aluminium, "Sulphur"
 * for sulfur, or groups like "AnyCopper". Read from {@code reference/material-aliases.json}.
 */
public final class MaterialAliases {
    /**
     * @param forms the forms that have the other name, or empty if all forms of the material have it
     */
    public record Alias(String alias, String material, Set<String> forms) {
        public boolean covers(MaterialForm form) {
            return forms.isEmpty() || forms.contains(form.name());
        }
    }

    private record Entry(String alias, String material, List<String> prefixes) {}

    private MaterialAliases() {}

    public static List<Alias> all() {
        return Holder.ALL;
    }

    private static final class Holder {
        static final List<Alias> ALL = ReferenceDataLoader.read("material-aliases.json", new TypeToken<List<Entry>>() {}).stream()
                .map(entry -> new Alias(entry.alias(), entry.material(), entry.prefixes() == null ? Set.of() : Set.copyOf(entry.prefixes())))
                .toList();
    }
}
