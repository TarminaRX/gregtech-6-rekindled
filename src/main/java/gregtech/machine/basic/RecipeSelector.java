package gregtech.machine.basic;

import gregtech.recipe.MachineRecipe;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** Decides which recipe a machine runs if its inputs fit several. */
@FunctionalInterface
public interface RecipeSelector {
    RecipeSelector FIRST = (machine, inputs) -> machine.recipes().find(machine.getLevel(), inputs);

    Optional<MachineRecipe> select(BasicMachineBlockEntity machine, List<ItemStack> inputs);
}
