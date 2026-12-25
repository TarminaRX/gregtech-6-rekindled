package gregtech.recipe.viewer;

import java.util.Map;
import java.util.Set;

/**
 * How NEI showed the recipes of one map, from the head of each file in {@code reference/recipes}. Only the maps that differ
 * from the usual are listed, and {@code NeiLookTest} compares the table with the files.
 *
 * @param isShown            whether NEI had a page for it at all
 * @param showsVoltage       whether it wrote "Usage", "Tier" and "Power" below the screen
 * @param combinesPower      whether it left out the energy per tick
 * @param power              what the energy per tick is divided by for the tier
 * @param specialPrefix      text in front of the recipe's special value, empty if it has none
 * @param specialSuffix      text after it, such as a unit
 */
public record NeiLook(boolean isShown, boolean showsVoltage, boolean combinesPower, long power, String specialPrefix,
                      String specialSuffix) {
    private static final NeiLook USUAL = new NeiLook(true, true, false, 1, "", "");
    private static final NeiLook FUEL = new NeiLook(true, true, true, 1, "", "");
    private static final Set<String> HIDDEN = Set.of("gt.recipe.assembler", "gt.recipe.autocrafting", "gt.recipe.chisel",
            "gt.recipe.cncmachine", "gt.recipe.vacuumfreezer", "mc.recipe.furnacefuel");
    private static final Set<String> WITHOUT_VOLTAGE = Set.of("gt.recipe.bumblequeen", "gt.recipe.other", "gt.recipe.trees");
    private static final Map<String, NeiLook> OTHERS = Map.of(
            "gt.recipe.blastfurnace", new NeiLook(false, false, false, 1, "Heat Capacity: ", " K"),
            "gt.recipe.cruciblealloying", new NeiLook(true, true, false, 1, "Temperature: ", " K"),
            "gt.recipe.cruciblesmelting", new NeiLook(true, true, false, 1, "Temperature: ", " K"),
            "gt.recipe.fusionreactor", new NeiLook(true, true, false, 1, "Start: ", " LU"),
            "gt.recipe.toolhead", new NeiLook(true, false, false, 0, "", ""));

    /** @param map full name in the original */
    public static NeiLook of(String map) {
        NeiLook other = OTHERS.get(map);
        if (other != null) return other;
        if (map.startsWith("gt.recipe.fuels.")) return FUEL;
        if (HIDDEN.contains(map)) return new NeiLook(false, true, false, 1, "", "");
        if (WITHOUT_VOLTAGE.contains(map)) return new NeiLook(true, false, false, 1, "", "");
        return USUAL;
    }

    public boolean hasSpecialValue() {
        return !specialPrefix.isEmpty() || !specialSuffix.isEmpty();
    }
}
