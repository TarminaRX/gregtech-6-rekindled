package gregtech.recipe;

import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.recipe.exported.ExportedRecipes;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Grows crystals under pressure. The number on the selector tag says how large they get. */
public final class AutoclaveRecipes {
    private static final String MAP = "gt.recipe.autoclave";
    private static final String CRYSTALLISABLE = "PROCESSING.CRYSTALLISABLE";
    private static final String STEAM = "steam";
    private static final String DISTILLED_WATER = "ic2distilledwater";
    private static final int STEAM_PER_TICK = 32;
    /** Three units of water for twenty ticks. */
    private static final int WATER = 3;
    private static final int TICKS_FOR_WATER = 20;

    public static final RecipeMap AUTOCLAVE = RecipeMap.of(MAP, List.of(ExportedRecipes.of(MAP), new GrowingGems()));

    private AutoclaveRecipes() {}

    /**
     * One line of {@code Loader_Recipes_Handlers}.
     *
     * @param tag number on the selector tag
     */
    private record Growth(int tag, String dust, int dusts, String gem, int gems, int duration) {}

    private static final class GrowingGems implements FluidRecipeSource {
        private static final List<Growth> GROWTHS = List.of(
                new Growth(0, "dustSmall", 1, "gemChipped", 1, 800), new Growth(0, "dust", 1, "gemChipped", 4, 3200),
                new Growth(1, "dustSmall", 2, "gemFlawed", 1, 1600), new Growth(1, "dust", 1, "gemFlawed", 2, 3200),
                new Growth(2, "dustSmall", 4, "gem", 1, 3200), new Growth(2, "dust", 1, "gem", 1, 3200),
                new Growth(3, "dustSmall", 8, "gemFlawless", 1, 6400), new Growth(3, "dust", 2, "gemFlawless", 1, 6400),
                new Growth(4, "dustSmall", 16, "gemExquisite", 1, 12_800), new Growth(4, "dust", 4, "gemExquisite", 1, 12_800),
                new Growth(5, "dustSmall", 32, "gemLegendary", 1, 25_600), new Growth(5, "dust", 8, "gemLegendary", 1, 25_600));

        @Override
        public Optional<MachineRecipe> find(Level level, MachineInputs inputs) {
            return GROWTHS.stream()
                    .filter(growth -> inputs.items().stream().anyMatch(item -> item.is(tagOf(growth).getItem())))
                    .flatMap(growth -> inputs.items().stream().flatMap(dust -> recipeFor(growth, dust).stream()))
                    .filter(inputs::areEnoughFor).findFirst();
        }

        private static Optional<MachineRecipe> recipeFor(Growth growth, ItemStack dust) {
            Optional<Material> material = MaterialItemLookup.contentOf(dust)
                    .filter(content -> content.form().name().equals(growth.dust)).map(Content::material).filter(GrowingGems::canGrow);
            if (material.isEmpty()) return Optional.empty();
            ItemStack gem = MaterialItemLookup.stack(growth.gem, material.get(), growth.gems);
            if (gem.isEmpty()) return Optional.empty();
            // Harder gems take more steam, but no longer.
            int effort = growth.duration * (1 + material.get().toolQuality());
            return Optional.of(new MachineRecipe(
                    List.of(RecipeInput.used(dust.copyWithCount(growth.dusts)), RecipeInput.kept(tagOf(growth))),
                    List.of(RecipeOutput.certain(gem)),
                    List.of(new FluidStack(GTFluids.get(STEAM), effort * STEAM_PER_TICK)),
                    List.of(new FluidStack(GTFluids.get(DISTILLED_WATER), effort * WATER / TICKS_FOR_WATER)), 0, growth.duration));
        }

        private static boolean canGrow(Material material) {
            return material.hasTag(CRYSTALLISABLE) && !material.hasTag(MaterialTags.ANTIMATTER) && !material.hasTag(MaterialTags.INVALID);
        }

        private static ItemStack tagOf(Growth growth) {
            return GTSelectorTags.all().get(growth.tag).toStack();
        }

        /** Every dust with each selector tag it grows with. */
        @Override
        public Stream<MachineRecipe> examples(Level level) {
            return RecipeExamples.allItems().flatMap(dust -> GROWTHS.stream().flatMap(growth -> recipeFor(growth, dust).stream()));
        }

        @Override
        public boolean accepts(Level level, ItemStack input) {
            return GROWTHS.stream().anyMatch(growth -> input.is(tagOf(growth).getItem()) || recipeFor(growth, input).isPresent());
        }

        @Override
        public boolean accepts(Level level, FluidStack input) {
            return input.is(GTFluids.get(STEAM));
        }
    }
}
