package gregtech.material;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Every material and form in the mod, and which combinations exist.
 *
 * <p>This is plain data and does not depend on Minecraft. It never changes after loading, so any thread may read it.
 */
public final class MaterialCatalog {
    private final Map<String, Material> materials;
    private final Map<String, MaterialForm> forms;
    private final Map<String, Map<String, String>> itemNames;

    /** @param itemNames English item names, by form name and then material name */
    public MaterialCatalog(List<Material> materials, List<MaterialForm> forms, Map<String, Map<String, String>> itemNames) {
        this.materials = indexByName(materials, Material::name);
        this.forms = indexByName(forms, MaterialForm::name);
        this.itemNames = itemNames;
    }

    /** The catalog exported from the original mod. Loaded once, on first use. */
    public static MaterialCatalog get() {
        return Holder.INSTANCE;
    }

    public Collection<Material> materials() {
        return materials.values();
    }

    public Collection<MaterialForm> forms() {
        return forms.values();
    }

    /** @throws IllegalArgumentException if there is no such material */
    public Material material(String name) {
        return require(materials, name, "material");
    }

    /** The material of that name, or empty if there is none. */
    public Optional<Material> find(String name) {
        return Optional.ofNullable(materials.get(name));
    }

    /** @throws IllegalArgumentException if there is no such form */
    public MaterialForm form(String name) {
        return require(forms, name, "form");
    }

    /** The materials that have an item in this form, without those that another material replaced. */
    public Stream<Material> materialsWithItem(MaterialForm form) {
        return withoutReplaced(form.itemMaterials());
    }

    /** The materials that have a block in this form, without those that another material replaced. */
    public Stream<Material> materialsWithBlock(MaterialForm form) {
        return withoutReplaced(form.blockMaterials());
    }

    /** The English name of an item, including the original mod's many special cases ("Ferru Leaf", not "Iron Leaf"). */
    public String englishName(MaterialForm form, Material material) {
        String name = itemNames.getOrDefault(form.name(), Map.of()).get(material.name());
        return name != null ? name : form.materialPre() + material.displayName() + form.materialPost();
    }

    private Stream<Material> withoutReplaced(List<String> names) {
        return names.stream().map(this::material).filter(material -> !material.isReplaced());
    }

    private static <T> Map<String, T> indexByName(List<T> entries, Function<T, String> nameOf) {
        Map<String, T> index = new LinkedHashMap<>();
        for (T entry : entries) {
            if (index.put(nameOf.apply(entry), entry) != null) {
                throw new IllegalArgumentException("Duplicate name: " + nameOf.apply(entry));
            }
        }
        return Collections.unmodifiableMap(index);
    }

    private static <T> T require(Map<String, T> index, String name, String kind) {
        T entry = index.get(name);
        if (entry == null) throw new IllegalArgumentException("Unknown " + kind + ": " + name);
        return entry;
    }

    private static final class Holder {
        static final MaterialCatalog INSTANCE = ReferenceDataLoader.loadCatalog();
    }
}
