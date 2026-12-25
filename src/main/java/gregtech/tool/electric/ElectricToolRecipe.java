package gregtech.tool.electric;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.energy.EnergyItem;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialTags;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectricTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Builds an electric tool around a battery, whose capacity and charge it keeps.
 *
 * @param pattern does not work mirrored
 * @param head    a form that the material has to have, even if the recipe does not use it
 * @param parts   the forms that have to be of one material, which becomes that of the tool. The rest is the housing
 */
public record ElectricToolRecipe(ElectricToolItem tool, ShapedRecipePattern pattern, String head, List<String> parts) implements CraftingRecipe {
    private static final int LEAST_TOOL_TYPES = 3;

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != pattern.width() || input.height() != pattern.height()) return false;
        for (int slot = 0; slot < input.size(); slot++) if (!pattern.ingredients().get(slot).test(input.getItem(slot))) return false;
        return headMaterial(input).filter(this::isGoodEnough).isPresent();
    }

    private boolean isGoodEnough(Material material) {
        return material.toolTypes() >= LEAST_TOOL_TYPES && material.toolQuality() >= 1 && !material.hasTag(MaterialTags.ANTIMATTER)
                && !material.hasTag(MaterialTags.WOOD) && !material.hasTag(MaterialTags.BOUNCY) && !material.hasTag(MaterialTags.STRETCHY)
                && MaterialItemLookup.find(MaterialCatalog.get().form(head), material).isPresent();
    }

    private Optional<Material> headMaterial(CraftingInput input) {
        List<Material> materials = input.items().stream()
                .flatMap(stack -> MaterialItemLookup.contentOf(stack).stream())
                .filter(content -> parts.contains(content.form().name()))
                .map(MaterialItemLookup.Content::material)
                .distinct().toList();
        return materials.size() == 1 ? Optional.of(materials.getFirst()) : Optional.empty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Optional<Material> head = headMaterial(input);
        if (head.isEmpty()) return ItemStack.EMPTY;
        List<ItemStack> batteries = input.items().stream()
                .filter(stack -> stack.getItem() instanceof EnergyItem && !(stack.getItem() instanceof MaterialToolItem)).toList();
        long capacity = batteries.stream().mapToLong(stack -> ((EnergyItem) stack.getItem()).capacity()).sum();
        long stored = batteries.stream().mapToLong(stack -> ((EnergyItem) stack.getItem()).stored(stack)).sum();
        ItemStack made = tool.create(new ToolMaterials(head.get(), MaterialCatalog.get().material(tool.type().housing())), capacity, stored);
        made.set(GTElectricTools.COMPONENTS, componentsOf(input));
        return made;
    }

    /** What a tool was made of. The charge belongs to the tool now, so nothing may take it out of here once more. */
    private static ItemContainerContents componentsOf(CraftingInput input) {
        return ItemContainerContents.fromItems(input.items().stream()
                .filter(stack -> !stack.isEmpty() && !stack.hasCraftingRemainingItem() && !(stack.getItem() instanceof MaterialToolItem))
                .map(stack -> stack.copyWithCount(1))
                .peek(stack -> stack.remove(GTDataComponents.STORED_ENERGY)).toList());
    }

    /** Only an example for the recipe book. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return tool.create(ToolMaterials.of("Steel", tool.type().housing()), tool.capacity(), tool.capacity());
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
        return GTElectricTools.RECIPE_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ElectricToolRecipe> {
        private static final Codec<ElectricToolItem> TOOL = BuiltInRegistries.ITEM.byNameCodec().comapFlatMap(
                item -> item instanceof ElectricToolItem tool ? DataResult.success(tool)
                        : DataResult.error(() -> item + " is no electric tool"), Objects::requireNonNull);
        private static final MapCodec<ElectricToolRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                TOOL.fieldOf("tool").forGetter(ElectricToolRecipe::tool),
                ShapedRecipePattern.MAP_CODEC.forGetter(ElectricToolRecipe::pattern),
                Codec.STRING.fieldOf("head").forGetter(ElectricToolRecipe::head),
                Codec.STRING.listOf().fieldOf("parts").forGetter(ElectricToolRecipe::parts)
        ).apply(instance, ElectricToolRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ElectricToolRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.registry(Registries.ITEM).map(item -> (ElectricToolItem) item, tool -> tool), ElectricToolRecipe::tool,
                ShapedRecipePattern.STREAM_CODEC, ElectricToolRecipe::pattern,
                ByteBufCodecs.STRING_UTF8, ElectricToolRecipe::head,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), ElectricToolRecipe::parts,
                ElectricToolRecipe::new);

        @Override
        public MapCodec<ElectricToolRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ElectricToolRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
