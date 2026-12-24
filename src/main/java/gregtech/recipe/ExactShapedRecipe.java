package gregtech.recipe;

import com.mojang.serialization.MapCodec;
import gregtech.registry.GTTools;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * A shaped recipe that does not work the other way round.
 *
 * <p>Vanilla accepts every pattern mirrored as well. That does not go together with items like extruder shapes, where the
 * side on which the tool lies decides what comes out.
 */
public final class ExactShapedRecipe extends ShapedRecipe {
    private ExactShapedRecipe(ShapedRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != getWidth() || input.height() != getHeight()) return false;
        for (int slot = 0; slot < input.size(); slot++) if (!getIngredients().get(slot).test(input.getItem(slot))) return false;
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTTools.EXACT_SHAPED_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ExactShapedRecipe> {
        private static final MapCodec<ExactShapedRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(ExactShapedRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, ExactShapedRecipe> STREAM_CODEC =
                ShapedRecipe.Serializer.STREAM_CODEC.map(ExactShapedRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<ExactShapedRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ExactShapedRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
