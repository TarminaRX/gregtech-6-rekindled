package gregtech.machine.handwork;

import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeInput;
import gregtech.recipe.RecipeMap;
import gregtech.recipe.RecipeMemory;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;
import java.util.Optional;

/** The recipes of a machine as far as somebody can do them by hand, which is what a machine of the first tier can do. */
record HandRecipes(RecipeMap map, RecipeMemory memory) {
    static final long STRENGTH = 32;

    HandRecipes(RecipeMap map) {
        this(map, new RecipeMemory());
    }

    /** Like a machine that is too weak, it does nothing if the right recipe needs more. */
    Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return map.find(level, inputs, memory).filter(recipe -> Math.abs(recipe.energyPerTick()) <= STRENGTH);
    }

    /**
     * Takes away what a recipe needs. All of it has to be there.
     *
     * @param inputs number of slots that it may come from, counting from the first
     * @param tanks  the same for fluids; the stacks in it are changed
     */
    static void useUp(MachineRecipe recipe, IItemHandlerModifiable slots, int inputs, List<FluidStack> tanks) {
        int taken = 0; // The same item twice has to come from two slots.
        for (RecipeInput needed : recipe.inputs()) {
            int slot = 0;
            while (slot < inputs && ((taken >> slot & 1) == 1 || !needed.isIn(slots.getStackInSlot(slot)))) slot++;
            if (slot == inputs) throw new IllegalStateException("Used up something that is not there: " + needed);
            taken |= 1 << slot;
            slots.extractItem(slot, needed.usedCount(), false);
        }
        for (FluidStack needed : recipe.fluidInputs()) {
            tanks.stream().filter(tank -> FluidStack.isSameFluidSameComponents(tank, needed) && tank.getAmount() >= needed.getAmount())
                    .findFirst().orElseThrow().shrink(needed.getAmount());
        }
    }
}
