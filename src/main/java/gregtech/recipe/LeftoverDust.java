package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialUnits;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Rules of a machine that takes something off a piece. The difference between what goes in and what comes out becomes
 * dust.
 *
 * @param rules  recipes without the dust, whose only input is a form of a material
 * @param chance of the dust, see {@link RecipeOutput}
 */
public record LeftoverDust(RecipeSource rules, int chance) implements RecipeSource {
    /** Less than this is lost. It is the smallest pile of dust. */
    private static final long SMALLEST_AMOUNT = MaterialUnits.UNIT / 72;

    @Override
    public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
        return rules.find(level, inputs).map(this::withDust);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return rules.accepts(level, input);
    }

    private MachineRecipe withDust(MachineRecipe recipe) {
        ItemStack input = recipe.inputs().getFirst().item();
        Material material = MaterialItemLookup.contentOf(input).map(Content::material).orElseThrow();
        long leftover = amountIn(input) - recipe.outputs().stream().mapToLong(output -> amountIn(output.item())).sum();
        ItemStack dust = leftover < SMALLEST_AMOUNT ? ItemStack.EMPTY : DustAmounts.pulverize(material, leftover);
        if (dust.isEmpty()) return recipe;
        return new MachineRecipe(recipe.inputs(), Stream.concat(recipe.outputs().stream(), Stream.of(new RecipeOutput(dust, chance))).toList(),
                recipe.fluidInputs(), recipe.fluidOutputs(), recipe.energyPerTick(), recipe.duration());
    }

    private static long amountIn(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).orElseThrow().form().amount() * stack.getCount();
    }
}
