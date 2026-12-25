package gregtech.material;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A substance: iron, bronze, coal, water. Combined with a {@link MaterialForm} it becomes an item, such as an iron plate.
 *
 * <p>Instances are read from {@code reference/materials.json}, which was exported from the original mod. The component
 * names match the JSON keys. Temperatures are in Kelvin, density is in g/cm³.
 *
 * @param id             number the original mod used as item damage; -1 for names that never had items
 * @param name           unique internal name, such as {@code WroughtIron}
 * @param registersAs    the material that replaced this one, or null when it stands for itself
 * @param hidden         whether creative tabs and recipe viewers leave it out
 * @param toolTypes      0 = no tools, 1 = flint-like, 2 = early tools, 3 = all tools
 * @param toolQuality    mining level, 0 to 15
 * @param handleMaterial the material that tool handles for this material are made of
 * @param formula        chemical formula for tooltips, or null
 * @param components     what it is made of, or null for elements and unknown mixtures
 * @param alloyRecipes   the mixtures that become this material when they are molten
 * @param targets        what each processing step turns it into; use {@link #resultOf} instead of reading this directly
 * @param tags           the original mod's flags, such as {@code PROPERTIES.VALUABLE}
 */
public record Material(
        int id, String name, String displayName, String registersAs, boolean hidden,
        String itemTextureSet, String blockTextureSet, MaterialColors colors,
        long meltingPoint, long boilingPoint, long plasmaPoint,
        double density, long protons, long electrons, long neutrons, long mass,
        int toolTypes, int toolQuality, long toolDurability, float toolSpeed, String handleMaterial,
        float heatDamage, long furnaceBurnTime, int oreMultiplier, int oreProcessingMultiplier,
        String formula, Composition components, List<Composition> alloyRecipes, List<String> byproducts,
        Map<ProcessingStep, MaterialAmount> targets, Set<String> tags) {

    /** Nine units fill a block of one cubic metre. Rounded like in the original, because temperatures depend on it. */
    private static final double KILOGRAMS_PER_UNIT_OF_DENSITY_ONE = 111.111111;

    public Material {
        alloyRecipes = alloyRecipes == null ? List.of() : List.copyOf(alloyRecipes);
        byproducts = byproducts == null ? List.of() : List.copyOf(byproducts);
        targets = targets == null ? Map.of() : Map.copyOf(targets);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    /** There is only one of each name. Looking at everything else as well would make every search for an item slow. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Material material && material.name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    /** Whether another material took this one's place. Replaced materials get no items of their own. */
    public boolean isReplaced() {
        return registersAs != null;
    }

    public boolean hasTag(String tag) {
        return tags.contains(tag);
    }

    /** The weight of an amount in kilograms. */
    public double weightOf(long amount) {
        return density * KILOGRAMS_PER_UNIT_OF_DENSITY_ONE * amount / MaterialUnits.UNIT;
    }

    /** What one unit of this material becomes. By default it stays itself, except that burning leaves nothing. */
    public MaterialAmount resultOf(ProcessingStep step) {
        MaterialAmount target = targets.get(step);
        if (target != null) return target;
        return new MaterialAmount(name, step == ProcessingStep.BURNING ? 0 : MaterialUnits.UNIT);
    }
}
