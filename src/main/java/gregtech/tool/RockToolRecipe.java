package gregtech.tool;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * Makes a primitive tool straight from rocks, without a separate head. All rocks have to be of the same kind, which
 * becomes the head material.
 *
 * @param handle name of the handle material, which does not depend on the rod that was used
 */
public record RockToolRecipe(MaterialToolItem tool, String handle, ShapedRecipePattern pattern) implements CraftingRecipe {
    private static final String ROCK = "rockGt";

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return pattern.matches(input) && rockMaterial(input).isPresent();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return rockMaterial(input).map(this::create).orElse(ItemStack.EMPTY);
    }

    private ItemStack create(Material head) {
        return tool.create(new ToolMaterials(head, MaterialCatalog.get().material(handle)));
    }

    private static Optional<Material> rockMaterial(CraftingInput input) {
        List<Material> materials = input.items().stream()
                .flatMap(stack -> MaterialItemLookup.contentOf(stack).stream())
                .filter(content -> content.form().name().equals(ROCK))
                .map(Content::material)
                .distinct()
                .toList();
        return materials.size() == 1 ? Optional.of(materials.getFirst()) : Optional.empty();
    }

    /** Only an example for the recipe book. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return create(MaterialCatalog.get().material("Stone"));
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return pattern.ingredients();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= pattern.width() && height >= pattern.height();
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.EQUIPMENT;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTTools.ROCK_TOOL_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<RockToolRecipe> {
        private static final MapCodec<RockToolRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ToolCodecs.TOOL.fieldOf("tool").forGetter(RockToolRecipe::tool),
                Codec.STRING.fieldOf("handle").forGetter(RockToolRecipe::handle),
                ShapedRecipePattern.MAP_CODEC.forGetter(RockToolRecipe::pattern)
        ).apply(instance, RockToolRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, RockToolRecipe> STREAM_CODEC = StreamCodec.composite(
                ToolCodecs.TOOL_STREAM, RockToolRecipe::tool,
                ByteBufCodecs.STRING_UTF8, RockToolRecipe::handle,
                ShapedRecipePattern.STREAM_CODEC, RockToolRecipe::pattern,
                RockToolRecipe::new);

        @Override
        public MapCodec<RockToolRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RockToolRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
