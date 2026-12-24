package gregtech.machine.melting;

import com.google.gson.reflect.TypeToken;
import gregtech.material.Composition;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.ReferenceDataLoader;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Which molten materials turn into which alloy. */
public final class AlloyBook {
    /** An amount of an ingredient, relative to the others of its mixture. */
    record Share(Material material, long amount) {}

    /** @param yield how much alloy the shares add up to; more or less than their sum for some, such as steel */
    record Mixture(Material alloy, long yield, List<Share> shares) {}

    /** One line of {@code alloys.json}: the alloys to look for when a material is in the pot, in this order. */
    private record Entry(String material, List<String> alloys) {}

    private static final Map<String, List<Material>> ALLOYS_WITH = new HashMap<>();
    private static final Map<String, List<Mixture>> MIXTURES = new HashMap<>();

    static {
        MaterialCatalog catalog = MaterialCatalog.get();
        for (Entry entry : ReferenceDataLoader.read("alloys.json", new TypeToken<List<Entry>>() {})) {
            ALLOYS_WITH.put(catalog.material(entry.material()).name(), entry.alloys().stream().map(catalog::material).toList());
        }
        catalog.materials().forEach(material -> MIXTURES.put(material.name(),
                material.alloyRecipes().stream().map(recipe -> read(material, recipe)).toList()));
        if (ALLOYS_WITH.isEmpty()) throw new IllegalStateException("There are no alloys");
    }

    private AlloyBook() {}

    /** Reads the data, if that has not happened yet. */
    public static void load() {}

    static List<Material> alloysWith(Material ingredient) {
        return ALLOYS_WITH.getOrDefault(ingredient.name(), List.of());
    }

    static List<Mixture> mixturesFor(Material alloy) {
        return MIXTURES.get(alloy.name());
    }

    private static Mixture read(Material alloy, Composition recipe) {
        List<Share> shares = recipe.parts().stream()
                .map(part -> new Share(MaterialCatalog.get().material(part.material()), Math.max(1, part.amount() / MaterialUnits.UNIT)))
                .toList();
        if (shares.isEmpty()) throw new IllegalStateException("A mixture for " + alloy.name() + " has no ingredients");
        return new Mixture(alloy, recipe.divider(), shares);
    }
}
