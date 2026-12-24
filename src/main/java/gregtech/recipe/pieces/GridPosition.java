package gregtech.recipe.pieces;

import net.minecraft.world.item.crafting.CraftingInput;

/**
 * Where in a crafting grid the ingredients lie.
 *
 * <p>Minecraft cuts off empty rows and columns before it asks a recipe, so it cannot tell. In the original, that decides
 * whether an ingot becomes nuggets or chunks. {@link gregtech.mixin.CraftingInputMixin} adds this to {@link CraftingInput}.
 */
public interface GridPosition {
    /** How many slots of the whole grid come before the first slot that is left of it. */
    int gregtech$slotsBefore();

    void gregtech$setSlotsBefore(int slots);

    static int slotsBefore(CraftingInput input) {
        return ((GridPosition) input).gregtech$slotsBefore();
    }
}
