package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.fluid.MaterialFluids;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.MatterState;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Takes elements apart into charged and neutral matter, one unit for each proton and neutron.
 *
 * <p>Dilithium and ancient debris become molten ender pearls instead. Those recipes are a list, so they come from the export.
 */
public final class MatterFabricatorRecipes {
    static final String CHARGED_MATTER = "chargedmatter";
    static final String NEUTRAL_MATTER = "neutralmatter";

    private static final String MAP = "gt.recipe.massfab";
    private static final String ELEMENT = "ATOMIC.ELEMENT";
    private static final List<String> SINGLE_FORMS = List.of("dust", "ingot", "plate", "plateGem", "gem");
    private static final List<String> BLOCK_FORMS = List.of("blockDust", "blockIngot", "blockPlate", "blockPlateGem", "blockGem");
    private static final int UNITS_IN_BLOCK = 9;
    private static final long ENERGY_PER_TICK = 1;
    private static final long DURATION_PER_PARTICLE = 131_072;

    public static final RecipeMap MATTER_FABRICATOR = RecipeMap.of(MAP, List.of(new ClashingRecipes(
            new Elements(), ExportedRecipes.of(MAP, recipe -> recipe.eut() != ENERGY_PER_TICK))));

    private MatterFabricatorRecipes() {}

    /** Every form and every fluid of every element. */
    private static final class Elements implements CandidateSource {
        private final Supplier<IndexedRecipes> recipes = Suppliers.memoize(() -> new IndexedRecipes(createAll()));

        @Override
        public void prepare() {
            recipes.get();
        }

        @Override
        public List<MachineRecipe> candidates(MachineInputs inputs) {
            return recipes.get().candidates(inputs);
        }

        @Override
        public boolean accepts(ItemStack input) {
            return recipes.get().accepts(input);
        }

        @Override
        public boolean accepts(FluidStack input) {
            return recipes.get().accepts(input);
        }
    }

    private static List<MachineRecipe> createAll() {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (Material material : MaterialCatalog.get().materials()) {
            if (material.isReplaced() || !material.hasTag(ELEMENT) || material.hasTag(MaterialTags.ANTIMATTER)) continue;
            if (material.protons() + material.neutrons() <= 0) continue;
            SINGLE_FORMS.forEach(form -> addItem(recipes, form, material, 1));
            BLOCK_FORMS.forEach(form -> addItem(recipes, form, material, UNITS_IN_BLOCK));
            for (MatterState state : List.of(MatterState.LIQUID, MatterState.GAS, MatterState.PLASMA)) {
                FluidStack fluid = MaterialFluids.stack(material, state, MaterialUnits.UNIT, Rounding.UP);
                if (!fluid.isEmpty()) recipes.add(ofFluid(material, fluid));
            }
        }
        return recipes;
    }

    private static void addItem(List<MachineRecipe> recipes, String form, Material material, int units) {
        ItemStack item = MaterialItemLookup.stack(form, material, 1);
        if (item.isEmpty()) return;
        recipes.add(new MachineRecipe(List.of(item), List.of(), matter(material.protons() * units, material.neutrons() * units),
                ENERGY_PER_TICK, duration(material) * units));
    }

    /** The original divides whatever it can, so that a machine starts with less. */
    private static MachineRecipe ofFluid(Material material, FluidStack fluid) {
        int divisor = Stream.of((long) fluid.getAmount(), material.protons(), material.neutrons())
                .map(BigInteger::valueOf).reduce(BigInteger.ZERO, BigInteger::gcd).intValueExact();
        return new MachineRecipe(List.of(), List.of(), List.of(fluid.copyWithAmount(fluid.getAmount() / divisor)),
                matter(material.protons() / divisor, material.neutrons() / divisor), ENERGY_PER_TICK, duration(material) / divisor);
    }

    private static long duration(Material material) {
        return (material.protons() + material.neutrons()) * DURATION_PER_PARTICLE;
    }

    private static List<FluidStack> matter(long charged, long neutral) {
        return Stream.of(matter(CHARGED_MATTER, charged), matter(NEUTRAL_MATTER, neutral)).filter(fluid -> !fluid.isEmpty()).toList();
    }

    /** Empty if there is none of it. */
    static FluidStack matter(String kind, long amount) {
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(GTFluids.get(kind), Math.toIntExact(amount));
    }
}
