package gregtech.material;

/**
 * An amount of a material.
 *
 * @param material name of the material, see {@link MaterialCatalog#material}
 * @param amount   how much, in {@link MaterialUnits}
 */
public record MaterialAmount(String material, long amount) {}
