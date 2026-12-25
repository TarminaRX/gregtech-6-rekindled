package gregtech.recipe;

import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/** Finds out about bumblebees, which do not exist yet. Until then it only takes what it needs for them. */
public final class BumblelyzerRecipes {
    public static final RecipeMap BUMBLELYZER = RecipeMap.of("gt.recipe.bumblelyzer", List.of(new Supplies()));

    private BumblelyzerRecipes() {}

    /** Honey for the bees and paper to write on. */
    private static final class Supplies implements RecipeSource {
        private static final List<String> HONEY = List.of("for.honey", "grc.honey", "honey", "honeydew");

        @Override
        public Optional<MachineRecipe> find(Level level, List<ItemStack> inputs) {
            return Optional.empty();
        }

        @Override
        public boolean accepts(Level level, ItemStack input) {
            return ItemStack.isSameItem(input, MaterialItemLookup.stack("plateTiny", MaterialCatalog.get().material("Paper"), 1));
        }

        @Override
        public boolean accepts(Level level, FluidStack input) {
            return HONEY.stream().anyMatch(honey -> input.is(GTFluids.get(honey)));
        }
    }
}
