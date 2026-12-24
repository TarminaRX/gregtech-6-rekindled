package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialGroup;

import java.util.List;

/** Magnetises rods and everything else made of iron, steel or neodymium. */
public final class PolarizerRecipes {
    private static final long DURATION_PER_UNIT = 144;

    public static final RecipeMap POLARIZER = RecipeMap.of("gt.recipe.polarizer", List.of(new MaterialSwapRecipes()
            .add(List.of(material("Neodymium")), material("NeodymiumMagnetic"), 128, DURATION_PER_UNIT)
            .add(anyIron(), material("IronMagnetic"), 16, DURATION_PER_UNIT)
            .add(MaterialGroup.STEEL.members(), material("SteelMagnetic"), 16, DURATION_PER_UNIT)));

    private PolarizerRecipes() {}

    /** Every kind of iron that is not steel, which the original calls "AnyIron". */
    public static List<Material> anyIron() {
        List<Material> steel = MaterialGroup.STEEL.members();
        return MaterialGroup.IRON_OR_STEEL.members().stream().filter(material -> !steel.contains(material)).toList();
    }

    private static Material material(String name) {
        return MaterialCatalog.get().material(name);
    }
}
