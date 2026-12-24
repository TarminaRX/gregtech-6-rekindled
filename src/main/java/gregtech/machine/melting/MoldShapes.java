package gregtech.machine.melting;

import com.google.gson.reflect.TypeToken;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.ReferenceDataLoader;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What can be cast in a mold, depending on which of its 5 by 5 squares are carved out.
 *
 * <p>A shape is a number with one bit for each square: {@code 5 * x + z}. It is saved in worlds.
 */
public final class MoldShapes {
    public static final int SQUARES_PER_SIDE = 5;
    public static final int SQUARES = SQUARES_PER_SIDE * SQUARES_PER_SIDE;
    public static final int UNCARVED = 0;

    private static final String NUGGET = "nugget";
    /** Materials that cool into crystals become the gem version of a plate. */
    private static final Map<String, String> CRYSTAL_FORMS = Map.of("plate", "plateGem", "plateTiny", "plateGemTiny");

    private record Entry(String form, List<Integer> shapes) {}

    private static final Map<Integer, MaterialForm> FORMS = new HashMap<>();

    static {
        for (Entry entry : ReferenceDataLoader.read("molds.json", new TypeToken<List<Entry>>() {})) {
            MaterialForm form = MaterialCatalog.get().form(entry.form());
            entry.shapes().forEach(shape -> FORMS.put(shape, form));
        }
        if (FORMS.isEmpty()) throw new IllegalStateException("There are no mold shapes");
    }

    private MoldShapes() {}

    public static int square(int x, int z) {
        return 1 << SQUARES_PER_SIDE * x + z;
    }

    public static boolean isCarved(int shape, int x, int z) {
        return (shape & square(x, z)) != 0;
    }

    /** The shape after a quarter turn. */
    public static int rotate(int shape) {
        int rotated = 0;
        for (int x = 0; x < SQUARES_PER_SIDE; x++) {
            for (int z = 0; z < SQUARES_PER_SIDE; z++) {
                if (isCarved(shape, x, z)) rotated |= square(z, SQUARES_PER_SIDE - 1 - x);
            }
        }
        return rotated;
    }

    /** What a shape makes. Any that means nothing else makes nuggets, one for each square. Empty if nothing is carved. */
    public static Optional<MaterialForm> formOf(int shape) {
        if (shape == UNCARVED) return Optional.empty();
        MaterialForm form = FORMS.get(shape);
        return Optional.of(form != null ? form : MaterialCatalog.get().form(NUGGET));
    }

    /** Like {@link #formOf(int)}, for a material that may need another form. */
    public static Optional<MaterialForm> formOf(int shape, Material material) {
        return formOf(shape).map(form -> suitedTo(material, form));
    }

    /** Every form that a material can be cast into, whether or not there is such an item. */
    public static Set<MaterialForm> formsFor(Material material) {
        return Stream.concat(FORMS.values().stream(), Stream.of(MaterialCatalog.get().form(NUGGET)))
                .map(form -> suitedTo(material, form)).collect(Collectors.toSet());
    }

    private static MaterialForm suitedTo(Material material, MaterialForm form) {
        String crystalForm = material.hasTag(MaterialTags.COOLS_TO_CRYSTAL) ? CRYSTAL_FORMS.get(form.name()) : null;
        return crystalForm == null ? form : MaterialCatalog.get().form(crystalForm);
    }

    /** How much material fills a shape. */
    public static long amountFor(int shape) {
        return formOf(shape).map(form -> form.name().equals(NUGGET)
                ? Integer.bitCount(shape) * (MaterialUnits.UNIT / 9) : form.amount()).orElse(0L);
    }
}
