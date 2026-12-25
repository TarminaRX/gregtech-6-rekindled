package gregtech.machine.basic;

import gregtech.machine.MachineInventory;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntFunction;

/**
 * Takes the ingredients of a recipe out of the input slots and tanks. They may be in any order.
 *
 * @param contents    what recipes see in a slot, which is more than an item if it is a connected cable
 * @param fromOutputs whether the fluids come out of the output tanks
 */
record RecipeInputs(MachineInventory inventory, IntFunction<ItemStack> contents, MachineTanks tanks, MachineRecipe recipe, boolean fromOutputs) {

    /** Uses up the ingredients as often as possible, at most {@code runs} times. Returns how often it worked. */
    int consume(int runs) {
        for (int done = 0; done < runs; done++) {
            int[] slots = findSlots();
            if (slots == null || !recipe.fluidInputs().stream().allMatch(fluid -> tanks.hasInput(fluid, fromOutputs))) return done;
            for (int i = 0; i < slots.length; i++) {
                RecipeInput input = recipe.inputs().get(i);
                if (!input.isKept()) inventory.extractItem(slots[i], input.usedCount(), false);
            }
            for (FluidStack fluid : recipe.fluidInputs()) tanks.use(fluid, fromOutputs);
        }
        return runs;
    }

    /** A slot for each ingredient, or null if something is missing. Two ingredients of the same item need two slots. */
    private int @Nullable [] findSlots() {
        int[] slots = new int[recipe.inputs().size()];
        boolean[] taken = new boolean[inventory.inputSlots()];
        for (int i = 0; i < slots.length; i++) {
            int slot = 0;
            while (slot < taken.length && (taken[slot] || !recipe.inputs().get(i).isIn(contents.apply(slot)))) slot++;
            if (slot == taken.length) return null;
            taken[slot] = true;
            slots[i] = slot;
        }
        return slots;
    }
}
