package gregtech.fluid;

import gregtech.recipe.MachineInputs;
import gregtech.recipe.MachineRecipe;
import gregtech.recipe.RecipeOutput;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * Cooking oil in an oven makes one more piece of meat or fish, for 50 litres, as the original's {@code RecipeMapFurnace}.
 * Meat substitutes such as tofu do not count.
 */
public final class CookingOil {
    public static final int USED = 50;
    private static final TagKey<Item> SUBSTITUTE = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:foods/meat_substitute"));

    private CookingOil() {}

    public static boolean is(FluidStack fluid) {
        return !fluid.isEmpty() && GTFluids.is(fluid.getFluid(), "COOKING_OIL");
    }

    /** The recipe of the furnace, with one more piece and the oil it takes if there is enough oil in the first tank. */
    public static MachineRecipe apply(MachineRecipe recipe, MachineInputs inputs) {
        if (inputs.fluids().isEmpty() || inputs.items().isEmpty() || recipe.outputs().isEmpty()) return recipe;
        FluidStack oil = inputs.fluids().getFirst();
        ItemStack input = inputs.items().getFirst();
        ItemStack output = recipe.outputs().getFirst().item();
        if (!is(oil) || oil.getAmount() < USED || input.is(SUBSTITUTE) || output.is(SUBSTITUTE) || !(isRawMeat(input) || isCookedMeat(output))) return recipe;
        List<RecipeOutput> outputs = List.of(RecipeOutput.certain(output.copyWithCount(output.getCount() + 1)));
        return new MachineRecipe(recipe.inputs(), outputs, List.of(oil.copyWithAmount(USED)), recipe.fluidOutputs(), recipe.energyPerTick(), recipe.duration());
    }

    private static boolean isRawMeat(ItemStack stack) {
        return stack.is(Tags.Items.FOODS_RAW_MEAT) || stack.is(Tags.Items.FOODS_RAW_FISH) || isMeatDust(stack, "MeatRaw");
    }

    private static boolean isCookedMeat(ItemStack stack) {
        return stack.is(Tags.Items.FOODS_COOKED_MEAT) || stack.is(Tags.Items.FOODS_COOKED_FISH) || isMeatDust(stack, "MeatCooked");
    }

    private static boolean isMeatDust(ItemStack stack, String material) {
        return MaterialItemLookup.contentOf(stack).filter(content -> content.material().name().equals(material)).isPresent();
    }
}
