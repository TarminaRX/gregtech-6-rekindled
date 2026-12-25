package gregtech.recipe;

import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Spins the oil out of oil sand, whatever ground it was found in. */
final class OilSandRecipes implements CandidateSource {
    private static final long ENERGY_PER_TICK = 16;
    private static final long DURATION = 128;
    private static final int OIL = 500;
    private static final int SAND = 4;

    /** Raw ore and ore blocks, but not small ores and those in bedrock. */
    static boolean isOilSand(String form, String material) {
        return form.startsWith("ore") && !form.equals("oreSmall") && !form.equals("oreBedrock") && material.equals("OilSand");
    }

    private static Optional<Content> oilSandIn(ItemStack input) {
        return MaterialItemLookup.contentOf(input).filter(content -> content.form().hasTag(MaterialTags.ORE_FORM)
                && isOilSand(content.form().name(), content.material().name()));
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        return inputs.items().stream().flatMap(item -> oilSandIn(item).map(ore -> spin(item, ore)).stream()).toList();
    }

    private static MachineRecipe spin(ItemStack input, Content ore) {
        MaterialCatalog catalog = MaterialCatalog.get();
        List<RecipeOutput> dusts = new ArrayList<>(List.of(
                RecipeOutput.certain(MaterialItemLookup.stack("dust", catalog.material("Sand"), SAND))));
        for (MaterialAmount stone : ore.form().byproducts()) {
            ItemStack dust = DustAmounts.dust(catalog.material(stone.material()), stone.amount());
            if (!dust.isEmpty()) dusts.add(RecipeOutput.certain(dust));
        }
        return new MachineRecipe(List.of(RecipeInput.used(input.copyWithCount(1))), dusts, List.of(),
                List.of(new FluidStack(GTFluids.get("oil"), OIL)), ENERGY_PER_TICK, DURATION);
    }

    @Override
    public boolean accepts(ItemStack input) {
        return oilSandIn(input).isPresent();
    }

    @Override
    public boolean accepts(FluidStack input) {
        return false;
    }
}
