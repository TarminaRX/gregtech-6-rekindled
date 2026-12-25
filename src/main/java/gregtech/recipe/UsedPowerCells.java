package gregtech.recipe;

import gregtech.machine.electric.PowerCellItem;
import gregtech.registry.GTPowerItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** A canning machine empties power cells, however much is left in them. The recipe in the export only fits full ones today. */
final class UsedPowerCells implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 256;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return inputs.stream().filter(UsedPowerCells::isUsed).findFirst().map(used -> new MachineRecipe(
                List.of(RecipeInput.used(used.copyWithCount(1))),
                List.of(RecipeOutput.certain(new ItemStack(GTPowerItems.empty(((PowerCellItem) used.getItem()).type().shape())))),
                List.of(), List.of(), ENERGY_PER_TICK, DURATION));
    }

    private static boolean isUsed(ItemStack stack) {
        return stack.getItem() instanceof PowerCellItem cell && cell.type().isFuel() && cell.stored(stack) < cell.capacity();
    }
}
