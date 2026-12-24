package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Makes paper out of the dust of wood, bark or paper and some water. */
final class BathPaper implements CandidateSource {
    private static final long DURATION = 16;
    private static final int WATER = 125;
    private static final int DISTILLED_WATER = 100;
    /** How much of each form makes a piece of paper. */
    private static final Map<String, Integer> DUSTS = Map.of("dust", 1, "dustSmall", 4, "dustTiny", 9);
    /** They count as wood, but are more like a metal, a leaf or a stone. */
    private static final Set<String> NOT_REALLY_WOOD = Set.of("AnyWood", "AnyMagicalWood", "LiveRoot", "PetrifiedWood", "Ironwood", "Steeleaf", "Fireleaf");

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (FluidStack fluid : inputs.fluids()) {
            if (!accepts(fluid)) continue;
            int amount = fluid.is(GTFluids.get("ic2distilledwater")) ? DISTILLED_WATER : WATER;
            for (ItemStack dust : inputs.items()) {
                countFor(dust).ifPresent(count -> recipes.add(new MachineRecipe(List.of(RecipeInput.used(dust.copyWithCount(count))),
                        List.of(RecipeOutput.certain(new ItemStack(Items.PAPER))), List.of(fluid.copyWithAmount(amount)), List.of(), 0, DURATION)));
            }
        }
        return recipes;
    }

    private static Optional<Integer> countFor(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).filter(content -> isFibrous(content.material())).map(content -> DUSTS.get(content.form().name()));
    }

    private static boolean isFibrous(Material material) {
        return material.name().equals("Paper") || material.hasTag(MaterialTags.WOOD) && !NOT_REALLY_WOOD.contains(material.name());
    }

    @Override
    public boolean accepts(ItemStack input) {
        return countFor(input).isPresent();
    }

    @Override
    public boolean accepts(FluidStack input) {
        return Waters.contain(input);
    }
}
