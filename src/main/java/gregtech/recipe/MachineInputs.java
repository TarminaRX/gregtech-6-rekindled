package gregtech.recipe;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * What a machine has in its input slots and input tanks. Must not be modified.
 *
 * @param items  one entry per slot; empty slots are empty stacks
 * @param fluids one entry per tank; empty tanks are empty stacks
 */
public record MachineInputs(List<ItemStack> items, List<FluidStack> fluids) {

    public boolean isEmpty() {
        return itemCount() + fluidCount() == 0;
    }

    /** How many slots have something in them. */
    int itemCount() {
        return (int) items.stream().filter(item -> !item.isEmpty()).count();
    }

    /** How many tanks have something in them. */
    int fluidCount() {
        return (int) fluids.stream().filter(fluid -> !fluid.isEmpty()).count();
    }

    /** Whether there is enough of everything a recipe needs. Whatever else is there does not matter. */
    boolean areEnoughFor(MachineRecipe recipe) {
        return haveIngredientsOf(recipe, true);
    }

    /** The same, but a single piece or drop of each ingredient will do. */
    boolean haveSomeOfEach(MachineRecipe recipe) {
        return haveIngredientsOf(recipe, false);
    }

    private boolean haveIngredientsOf(MachineRecipe recipe, boolean enough) {
        for (FluidStack needed : recipe.fluidInputs()) if (!haveFluid(needed, enough)) return false;
        // If a recipe needs the same item twice, it has to be in two slots.
        int taken = 0;
        for (RecipeInput needed : recipe.inputs()) {
            int slot = 0;
            while (slot < items.size() && ((taken >> slot & 1) == 1 || !isIn(items.get(slot), needed, enough))) slot++;
            if (slot == items.size()) return false;
            taken |= 1 << slot;
        }
        return true;
    }

    private boolean haveFluid(FluidStack needed, boolean enough) {
        for (FluidStack present : fluids) {
            if (FluidStack.isSameFluidSameComponents(present, needed) && (!enough || present.getAmount() >= needed.getAmount())) return true;
        }
        return false;
    }

    private static boolean isIn(ItemStack stack, RecipeInput needed, boolean enough) {
        return enough ? needed.isIn(stack) : ItemStack.isSameItemSameComponents(stack, needed.item());
    }

    /** The number of the first slot, or of the first tank after all slots, that has something a recipe needs. */
    int firstPlaceOf(MachineRecipe recipe) {
        for (int slot = 0; slot < items.size(); slot++) {
            for (RecipeInput needed : recipe.inputs()) if (ItemStack.isSameItemSameComponents(items.get(slot), needed.item())) return slot;
        }
        for (int tank = 0; tank < fluids.size(); tank++) {
            for (FluidStack needed : recipe.fluidInputs()) {
                if (FluidStack.isSameFluidSameComponents(fluids.get(tank), needed)) return items.size() + tank;
            }
        }
        return Integer.MAX_VALUE;
    }

    public MachineInputs copy() {
        return new MachineInputs(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList());
    }

    public boolean matches(MachineInputs other) {
        if (items.size() != other.items.size() || fluids.size() != other.fluids.size()) return false;
        for (int i = 0; i < items.size(); i++) if (!ItemStack.matches(items.get(i), other.items.get(i))) return false;
        for (int i = 0; i < fluids.size(); i++) if (!FluidStack.matches(fluids.get(i), other.fluids.get(i))) return false;
        return true;
    }
}
