package gregtech.machine.basic;

import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;

import java.util.Optional;

/** Decides which recipe a machine runs if its inputs fit several. */
@FunctionalInterface
public interface RecipeSelector {
    RecipeSelector FIRST = (machine, inputs) -> machine.recipes().find(machine.getLevel(), inputs);

    Optional<MachineRecipe> select(BasicMachineBlockEntity machine, MachineInputs inputs);
}
