package gregtech.recipe;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.material.MaterialUnits.Rounding;
import gregtech.material.ProcessingStep;
import gregtech.registry.DustPiles;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Coal and the like as dust, floating in molten calcite, which makes three times as much of it as a fire and leaves half
 * the ashes. The rule of the original's {@code Loader_Fuels}.
 *
 * <p>As in the original, the energy is a cost: it is negative for what comes out.
 */
public final class FluidizedBedFuels implements FluidRecipeSource {
    public static final RecipeMap FUELS = RecipeMap.of("gt.recipe.fuels.fluidbed", List.of(new FluidizedBedFuels()));

    private static final List<String> MATERIALS = List.of("Charcoal", "Coal", "CoalCoke", "Lignite", "LigniteCoke", "Anthracite",
            "Prismane", "Lonsdaleite", "PetroleumCoke", "Peat", "PeatBituminous");
    private static final List<String> FORMS = List.of("blockDust", "dust", "dustSmall", "dustTiny", "dustDiv72");
    private static final int CALCITE_PER_DUST = 72;
    private static final int MULTIPLIER = 3;
    private static final long ENERGY_PER_BURN_TICK = 25;

    private final Supplier<IndexedRecipes> recipes = Suppliers.memoize(FluidizedBedFuels::create);

    private FluidizedBedFuels() {}

    private static IndexedRecipes create() {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (String name : MATERIALS) {
            Material material = MaterialCatalog.get().material(name);
            for (String form : FORMS) {
                ItemStack fuel = MaterialItemLookup.stack(form, material, 1);
                if (!fuel.isEmpty()) recipes.add(recipe(material, MaterialCatalog.get().form(form).amount(), fuel));
            }
        }
        return new IndexedRecipes(recipes);
    }

    /** @param amount how much of the material a piece of the fuel is */
    private static MachineRecipe recipe(Material material, long amount, ItemStack fuel) {
        long energyPerDust = material.furnaceBurnTime() * MULTIPLIER * ENERGY_PER_BURN_TICK;
        MaterialAmount burnt = material.resultOf(ProcessingStep.BURNING);
        long ashes = MaterialUnits.convert(burnt.amount(), 2 * MaterialUnits.UNIT, amount, Rounding.DOWN);
        ItemStack left = DustPiles.of(MaterialCatalog.get().material(burnt.material()), ashes);
        FluidStack calcite = new FluidStack(GTFluids.get("molten.calcite"), Math.toIntExact(perDust(CALCITE_PER_DUST, amount)));
        return new MachineRecipe(List.of(RecipeInput.used(fuel)), left.isEmpty() ? List.of() : List.of(RecipeOutput.certain(left)),
                List.of(calcite), List.of(), -1, perDust(energyPerDust, amount));
    }

    private static long perDust(long value, long amount) {
        return MaterialUnits.convert(value, MaterialUnits.UNIT, amount, Rounding.DOWN);
    }

    public List<MachineRecipe> recipes() {
        return recipes.get().recipes();
    }

    @Override
    public void prepare() {
        recipes.get();
    }

    @Override
    public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
        return recipes.get().find(level, inputs);
    }

    @Override
    public boolean accepts(Level level, ItemStack input) {
        return recipes.get().accepts(input);
    }

    @Override
    public boolean accepts(Level level, FluidStack input) {
        return recipes.get().accepts(input);
    }
}
