package gregtech.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.registry.GTSelectorTags;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/**
 * A shaped recipe that does not work the other way round. Vanilla accepts all of them mirrored, but some recipes only
 * differ in the side on which the tool lies.
 */
public final class UnmirroredRecipe extends ShapedRecipe {
    private final ShapedRecipePattern pattern;
    private final ItemStack result;

    public UnmirroredRecipe(ShapedRecipePattern pattern, ItemStack result) {
        super("", CraftingBookCategory.MISC, pattern, result);
        this.pattern = pattern;
        this.result = result;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != getWidth() || input.height() != getHeight()) return false;
        for (int slot = 0; slot < input.size(); slot++) {
            if (!getIngredients().get(slot).test(input.getItem(slot))) return false;
        }
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTSelectorTags.UNMIRRORED_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<UnmirroredRecipe> {
        private static final MapCodec<UnmirroredRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, UnmirroredRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, UnmirroredRecipe> STREAM_CODEC = StreamCodec.composite(
                ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                UnmirroredRecipe::new);

        @Override
        public MapCodec<UnmirroredRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, UnmirroredRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
