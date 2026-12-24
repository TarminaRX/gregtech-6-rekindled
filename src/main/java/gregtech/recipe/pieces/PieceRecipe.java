package gregtech.recipe.pieces;

import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * Joins or splits whatever pieces of a single material lie in the grid, by the {@link PieceRules}.
 *
 * <p>As one recipe instead of tens of thousands, it costs next to nothing to load and to send to players. The game tries
 * recipes in no particular order, so this one steps back by itself if any other fits.
 */
public final class PieceRecipe extends CustomRecipe {
    public PieceRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !resultFor(input).isEmpty() && !OneKindRecipes.of(level.getRecipeManager()).anyMatches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return resultFor(input);
    }

    private static ItemStack resultFor(CraftingInput input) {
        Optional<Content> material = Optional.empty();
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            Optional<Content> content = MaterialItemLookup.contentOf(stack);
            if (content.isEmpty() || material.isPresent() && !material.equals(content)) return ItemStack.EMPTY;
            material = content;
        }
        return material.map(content -> PieceRules.resultFor(content, input.ingredientCount(), GridPosition.slotsBefore(input)))
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTTools.PIECES_SERIALIZER.get();
    }
}
