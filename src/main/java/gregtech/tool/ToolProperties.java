package gregtech.tool;

import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;

/**
 * How one kind of tool behaves, no matter what it is made of.
 *
 * <p>Wear is in hundredths of what vanilla would call one point of durability. That is fine enough for a hammer to lose
 * a quarter of a point per block.
 *
 * @param headForm           name of the form its head is crafted from
 * @param wearPerBlock       wear for a block of hardness 1; harder blocks cost more in proportion
 * @param wearPerConversion  extra wear for each dropped item the tool turns into something else
 * @param wearPerCraft       wear for each use in a crafting grid
 * @param wearPerHit         wear for each creature hit
 * @param wearPerUse         wear for using it on a block at normal effort
 * @param attackDamage       damage on top of that of a bare hand and of the material
 * @param speedMultiplier    how fast it mines compared to a plain tool of the same material
 * @param exhaustionPerHit   food exhaustion for each creature hit, on top of vanilla's 0.1
 */
public record ToolProperties(
        String headForm, long wearPerBlock, long wearPerConversion, long wearPerCraft, long wearPerHit, long wearPerUse,
        float attackDamage, float speedMultiplier, float exhaustionPerHit) {

    public MaterialForm head() {
        return MaterialCatalog.get().form(headForm);
    }
}
