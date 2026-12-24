package gregtech.material;

import java.util.List;

/**
 * What a material is made of.
 *
 * @param divider how many units of the material the listed parts add up to
 * @param parts   the ingredients for {@code divider} units
 */
public record Composition(long divider, List<MaterialAmount> parts) {}
