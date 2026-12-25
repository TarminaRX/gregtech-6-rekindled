package gregtech.book;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTBooks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * A shapeless recipe that keeps what a book or printed pages say, as the original's {@code CR.KEEPNBT} does: dyeing a
 * book, and binding printed pages. The result takes over everything of the first ingredient that has a text.
 */
public final class TextKeepingRecipe extends ShapelessRecipe {
    private TextKeepingRecipe(ShapelessRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            if (stack.has(GTBooks.BOOK.get()) || stack.has(DataComponents.WRITTEN_BOOK_CONTENT)) {
                result.applyComponents(stack.getComponentsPatch());
                break;
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTBooks.TEXT_KEEPING_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<TextKeepingRecipe> {
        private static final MapCodec<TextKeepingRecipe> CODEC = RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(TextKeepingRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, TextKeepingRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(TextKeepingRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<TextKeepingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TextKeepingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
