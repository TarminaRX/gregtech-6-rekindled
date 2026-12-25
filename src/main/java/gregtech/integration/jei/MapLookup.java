package gregtech.integration.jei;

import gregtech.recipe.viewer.IndexedRecipe;
import gregtech.recipe.viewer.RecipeIndex;
import gregtech.recipe.viewer.ShownRecipes;
import gregtech.recipe.viewer.ViewedMap;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Answers JEI for one page from the index, as NEI asked the original's recipe maps for an item. JEI gets recipes that are
 * read only when it draws them, because it keeps all of a page in a list, and the extruder alone has 320,000.
 */
final class MapLookup implements ISimpleRecipeManagerPlugin<IndexedRecipe> {
    private final ViewedMap map;

    MapLookup(ViewedMap map) {
        this.map = map;
    }

    @Override
    public boolean isHandledInput(ITypedIngredient<?> ingredient) {
        return index().map(index -> keysOf(ingredient).stream().anyMatch(key -> index.isUsed(map, key))).orElse(false);
    }

    @Override
    public boolean isHandledOutput(ITypedIngredient<?> ingredient) {
        return index().map(index -> keysOf(ingredient).stream().anyMatch(key -> index.isProduced(map, key))).orElse(false);
    }

    @Override
    public List<IndexedRecipe> getRecipesForInput(ITypedIngredient<?> ingredient) {
        return index().map(index -> {
            Optional<ItemStack> stack = ingredient.getItemStack();
            if (stack.isPresent()) return index.usingUnread(map, stack.get());
            return fluidOf(ingredient).map(fluid -> index.usingUnread(map, fluid.getFluid())).orElse(List.of());
        }).orElse(List.of());
    }

    @Override
    public List<IndexedRecipe> getRecipesForOutput(ITypedIngredient<?> ingredient) {
        return index().map(index -> {
            Optional<ItemStack> stack = ingredient.getItemStack();
            if (stack.isPresent()) return index.producingUnread(map, stack.get());
            return fluidOf(ingredient).map(fluid -> index.producingUnread(map, fluid.getFluid())).orElse(List.of());
        }).orElse(List.of());
    }

    /** Read one by one as JEI turns the pages. */
    @Override
    public List<IndexedRecipe> getAllRecipes() {
        return index().map(index -> index.allUnread(map)).orElse(List.of());
    }

    /** Starts the index if the world was not there yet when JEI was ready. */
    private static Optional<RecipeIndex> index() {
        if (!ShownRecipes.isStarted() && Minecraft.getInstance().level != null) ShownRecipes.start(Minecraft.getInstance().level);
        return ShownRecipes.get();
    }

    private static Set<Object> keysOf(ITypedIngredient<?> ingredient) {
        Optional<ItemStack> stack = ingredient.getItemStack();
        if (stack.isPresent()) return RecipeIndex.keysOf(stack.get());
        return fluidOf(ingredient).<Set<Object>>map(fluid -> Set.of(fluid.getFluid())).orElse(Set.of());
    }

    private static Optional<FluidStack> fluidOf(ITypedIngredient<?> ingredient) {
        return ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).filter(fluid -> !fluid.isEmpty());
    }
}
