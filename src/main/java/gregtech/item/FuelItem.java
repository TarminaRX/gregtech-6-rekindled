package gregtech.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;

/** An item that burns in a furnace. */
public final class FuelItem extends Item {
    private final int burnTime;

    /** @param burnTime in ticks */
    public FuelItem(int burnTime) {
        super(new Properties());
        this.burnTime = burnTime;
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        return burnTime;
    }
}
