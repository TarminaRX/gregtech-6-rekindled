package gregtech.machine.basic;

import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Lets machines do everything a normal furnace can, including the recipes of other mods and data packs. */
public final class FurnaceRecipeSource implements RecipeSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 16;

    /** Remembers the last recipe, because machines ask for the same one again and again. */
    private final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> furnace =
            RecipeManager.createCheck(RecipeType.SMELTING);

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        SingleRecipeInput input = new SingleRecipeInput(inputs.getFirst());
        return furnace.getRecipeFor(input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                .filter(output -> !output.isEmpty())
                .map(output -> new MachineRecipe(
                        List.of(inputs.getFirst().copyWithCount(1)), List.of(output), ENERGY_PER_TICK, DURATION));
    }
}
