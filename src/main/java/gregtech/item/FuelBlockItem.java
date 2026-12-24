package gregtech.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;

/** A block that burns for its own time in a furnace, whatever its tags say. */
public final class FuelBlockItem extends BlockItem {
    private final int burnTime;

    /** @param burnTime in ticks, or 0 if it is no fuel */
    public FuelBlockItem(Block block, int burnTime) {
        super(block, new Properties());
        this.burnTime = burnTime;
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        return burnTime;
    }
}
