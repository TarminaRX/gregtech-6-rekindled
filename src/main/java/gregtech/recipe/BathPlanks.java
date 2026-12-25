package gregtech.recipe;

import com.google.common.base.Suppliers;
import gregtech.registry.GTFluids;
import gregtech.registry.GTWoods;
import gregtech.registry.GTWoods.Planks;
import gregtech.registry.OldItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Oil from plants or coal makes treated planks and slabs of any others, see {@code RecipeMapBath}.
 *
 * <p>The original works most of them out while a bath runs. Only a few are in its lists, and those come first.
 */
final class BathPlanks implements CandidateSource {
    private static final int OIL = 100;
    private static final int DURATION = 144;
    private static final String CREOSOTE = "creosote";
    private static final List<String> OILS = List.of("seedoil", "linoil", "hempoil", "nutoil", "binnie.juiceolive", "sunfloweroil", CREOSOTE);
    private static final String TREATED = "WoodTreated";
    /** Planks that are the plate of a material as well. */
    private static final Set<String> PLATES = Set.of("wood", "rainbowood");

    /** @param isListed whether the original has it in a list for this fluid */
    private record Wood(boolean isSlab, boolean isListed) {}

    private final boolean onlyListed;
    private final Supplier<Map<Item, Wood>> woods = Suppliers.memoize(BathPlanks::findAll);
    private final Supplier<Set<Fluid>> oils = Suppliers.memoize(() -> OILS.stream().map(GTFluids::get).collect(Collectors.toUnmodifiableSet()));

    BathPlanks(boolean onlyListed) {
        this.onlyListed = onlyListed;
    }

    private static Map<Item, Wood> findAll() {
        Map<Item, Wood> woods = new HashMap<>();
        for (Planks planks : GTWoods.allPlanks()) {
            if (planks.material().equals(TREATED)) continue;
            woods.put(planks.planks().asItem(), new Wood(false, !planks.isFireproof() && PLATES.contains(planks.name())));
            woods.put(planks.slab().asItem(), new Wood(true, !planks.isFireproof() && planks.name().equals("wood")));
        }
        OldItems.find("minecraft:planks", OldItems.ANY_META).forEach(item -> woods.put(item, new Wood(false, false)));
        OldItems.find("minecraft:wooden_slab", OldItems.ANY_META).forEach(item -> woods.put(item, new Wood(true, true)));
        return woods;
    }

    @Override
    public List<MachineRecipe> candidates(MachineInputs inputs) {
        List<MachineRecipe> recipes = new ArrayList<>();
        for (ItemStack item : inputs.items()) {
            Wood wood = woods.get().get(item.getItem());
            if (wood == null) continue;
            for (FluidStack fluid : inputs.fluids()) if (works(wood, fluid)) recipes.add(recipe(item, fluid, wood.isSlab));
        }
        return recipes;
    }

    private boolean works(Wood wood, FluidStack fluid) {
        if (!accepts(fluid)) return false;
        return !onlyListed || wood.isListed && (!wood.isSlab || fluid.is(GTFluids.get(CREOSOTE)));
    }

    private static MachineRecipe recipe(ItemStack wood, FluidStack oil, boolean isSlab) {
        int part = isSlab ? 2 : 1;
        Planks treated = GTWoods.planks().stream().filter(planks -> planks.material().equals(TREATED) && !planks.isFireproof()).findFirst().orElseThrow();
        ItemStack result = isSlab ? treated.slab().toStack() : new ItemStack(treated.planks());
        return new MachineRecipe(List.of(RecipeInput.used(wood.copyWithCount(1))), List.of(RecipeOutput.certain(result)),
                List.of(oil.copyWithAmount(OIL / part)), List.of(), 0, DURATION / part);
    }

    @Override
    public boolean accepts(ItemStack input) {
        Wood wood = woods.get().get(input.getItem());
        return wood != null && (!onlyListed || wood.isListed);
    }

    @Override
    public boolean accepts(FluidStack input) {
        return oils.get().contains(input.getFluid());
    }
}
