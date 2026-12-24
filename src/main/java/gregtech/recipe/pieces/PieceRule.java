package gregtech.recipe.pieces;

import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;

/**
 * Turns a number of pieces in one form into pieces of the same material in another form.
 *
 * @param slotsBefore for a single piece, which often can become several things: how many slots have to be empty before
 *                    it. After the last rule for a form it starts again with the first
 */
public record PieceRule(MaterialForm input, int inputCount, MaterialForm output, int outputCount, int slotsBefore) {
    /** What comes out, or an empty stack if there is no such item of the material. */
    public ItemStack resultFor(Material material) {
        return MaterialItemLookup.stack(output.name(), material, outputCount);
    }
}
