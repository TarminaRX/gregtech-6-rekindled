package gregtech.material;

import java.util.Map;
import java.util.Set;

/** How long a material item burns in a furnace, by the rules of the original's fuel handler in {@code GT_API_Proxy}. */
public final class FurnaceFuel {
    /** Ticks that one item takes to smelt. */
    public static final int TICKS_PER_SMELT = 200;
    /** Heat units that a furnace makes in one tick, which the tooltip shows next to the burn time. */
    public static final int HEAT_PER_TICK = 25;
    /** The longest a single item may burn: 160 smelts. */
    private static final int LONGEST = 32_000;
    public static final String BURNABLE_FORM = "PREFIX.BURNABLE";

    /** Forms of wood that burn at least this many ticks, whatever their wood is worth. */
    private static final Map<String, Integer> WOOD_AT_LEAST = Map.of(
            "stick", TICKS_PER_SMELT / 2,
            "stickLong", TICKS_PER_SMELT,
            "blockPlate", TICKS_PER_SMELT * 27 / 2,
            "crateGtPlate", TICKS_PER_SMELT * 51 / 2,
            "crateGt64Plate", TICKS_PER_SMELT * 195 / 2);

    /** Materials of wood that the original did not count as "any wood": those of other mods made from leaves, bark and stone. */
    private static final Set<String> NOT_ANY_WOOD = Set.of("AnyMagicalWood", "Bark", "Fireleaf", "Ironwood", "LiveRoot", "PetrifiedWood", "Steeleaf");

    private FurnaceFuel() {}

    /** @return ticks, 0 if it does not burn */
    public static int burnTime(MaterialForm form, Material material) {
        long ticks;
        if (form.name().equals("oreRaw")) {
            ticks = material.furnaceBurnTime();
        } else if (form.name().equals("blockRaw")) {
            ticks = material.furnaceBurnTime() * 10;
        } else if (form.hasTag(BURNABLE_FORM)) {
            ticks = share(material, form.amount());
            MaterialCatalog catalog = MaterialCatalog.get();
            for (MaterialAmount byproduct : form.byproducts()) ticks += share(catalog.material(byproduct.material()), byproduct.amount());
            Integer atLeast = WOOD_AT_LEAST.get(form.name());
            if (atLeast != null && isAnyWood(material)) ticks = Math.max(atLeast, ticks);
        } else {
            return 0;
        }
        return Math.clamp(ticks, 0, LONGEST);
    }

    /** {@code ANY.Wood.mToThis}, which the export does not list. */
    static boolean isAnyWood(Material material) {
        return material.hasTag(MaterialTags.WOOD) && !NOT_ANY_WOOD.contains(material.name());
    }

    private static long share(Material material, long amount) {
        if (amount <= 0) return 0;
        return MaterialUnits.convert(material.furnaceBurnTime(), MaterialUnits.UNIT, amount, MaterialUnits.Rounding.DOWN);
    }
}
