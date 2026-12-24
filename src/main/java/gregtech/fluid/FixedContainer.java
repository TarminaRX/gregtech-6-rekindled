package gregtech.fluid;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * An item that is either empty or full, and becomes another item in between.
 *
 * @param empty  what is left once it is emptied
 * @param full   the full one. Its components count, because all potions are the same item
 * @param amount how much fits into it
 */
record FixedContainer(Item empty, ItemStack full, Fluid fluid, int amount) {
    FluidStack contents() {
        return new FluidStack(fluid, amount);
    }
}
