package gregtech.recipe;

import gregtech.bee.BeeStacks;
import gregtech.bee.BumblebeeItem;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/** Writes down the genes of bumblebees. */
public final class BumblelyzerRecipes {
    public static final RecipeMap BUMBLELYZER = RecipeMap.of("gt.recipe.bumblelyzer", List.of(new Scanning()));

    private BumblelyzerRecipes() {}

    /** Takes honey for the bees and paper to write on. Bees that were here before just pass through, but not without any honey at all. */
    private static final class Scanning implements FluidRecipeSource {
        private static final List<String> HONEY = List.of("for.honey", "grc.honey", "honey", "honeydew");
        private static final int HONEY_PER_BEE = 10;
        private static final long ENERGY_PER_TICK = 16;
        private static final long DURATION = 64;

        @Override
        public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
            Optional<FluidStack> honey = inputs.fluids().stream().filter(Scanning::isHoney).findFirst();
            if (honey.isEmpty()) return Optional.empty();
            // As in the original, only the first bee counts.
            return inputs.items().stream().filter(item -> BeeStacks.itemOf(item) != null).findFirst()
                    .map(bee -> scan(bee.copyWithCount(1), honey.get())).filter(inputs::areEnoughFor);
        }

        private static MachineRecipe scan(ItemStack bee, FluidStack honey) {
            BumblebeeItem item = BeeStacks.itemOf(bee);
            if (item.stage().isScanned()) return new MachineRecipe(List.of(bee), List.of(bee), ENERGY_PER_TICK, 1);
            return new MachineRecipe(List.of(RecipeInput.used(bee), RecipeInput.used(paper())),
                    List.of(RecipeOutput.certain(BeeStacks.with(bee, item.stage().scanned()))),
                    List.of(honey.copyWithAmount(HONEY_PER_BEE)), List.of(), ENERGY_PER_TICK, DURATION);
        }

        private static ItemStack paper() {
            return MaterialItemLookup.stack("plateTiny", MaterialCatalog.get().material("Paper"), 1);
        }

        private static boolean isHoney(FluidStack fluid) {
            return HONEY.stream().anyMatch(honey -> fluid.is(GTFluids.get(honey)));
        }

        @Override
        public boolean accepts(Level level, ItemStack input) {
            return BeeStacks.itemOf(input) != null || ItemStack.isSameItem(input, paper());
        }

        @Override
        public boolean accepts(Level level, FluidStack input) {
            return isHoney(input);
        }
    }
}
