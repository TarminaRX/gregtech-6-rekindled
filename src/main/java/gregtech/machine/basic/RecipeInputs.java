package gregtech.machine.basic;

import gregtech.machine.MachineInventory;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import net.neoforged.neoforge.fluids.FluidStack;

/** Takes the ingredients of a recipe out of the input slots and tanks. They may be in any order. */
record RecipeInputs(MachineInventory inventory, MachineTanks tanks, MachineRecipe recipe) {

    /** Uses up the ingredients as often as possible, at most {@code runs} times. Returns how often it worked. */
    int consume(int runs) {
        int done = 0;
        while (done < runs && hasEverything()) {
            for (RecipeInput input : recipe.inputs()) {
                if (!input.isKept()) inventory.extractItem(slotWith(input), input.usedCount(), false);
            }
            for (FluidStack fluid : recipe.fluidInputs()) tanks.use(fluid);
            done++;
        }
        return done;
    }

    boolean hasEverything() {
        return recipe.inputs().stream().allMatch(input -> slotWith(input) >= 0)
                && recipe.fluidInputs().stream().allMatch(tanks::hasInput);
    }

    private int slotWith(RecipeInput input) {
        for (int slot = 0; slot < inventory.inputSlots(); slot++) {
            if (input.isIn(inventory.getStackInSlot(slot))) return slot;
        }
        return -1;
    }
}
