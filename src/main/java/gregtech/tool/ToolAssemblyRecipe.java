package gregtech.tool;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialForm;
import gregtech.registry.GTTools;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.MaterialItemLookup.Content;
import gregtech.resource.MaterialItemTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Puts a tool head on a rod. The materials of both carry over to the tool. */
public final class ToolAssemblyRecipe extends CustomRecipe {
    private static final MaterialForm ROD = MaterialCatalog.get().form("stick");

    private final MaterialToolItem tool;
    private final MaterialForm headForm;

    public ToolAssemblyRecipe(MaterialToolItem tool) {
        super(CraftingBookCategory.EQUIPMENT);
        this.tool = tool;
        this.headForm = tool.properties().headForm()
                .orElseThrow(() -> new IllegalArgumentException(tool + " is not made from a head"));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findMaterials(input).isPresent();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return findMaterials(input).map(tool::create).orElse(ItemStack.EMPTY);
    }

    private Optional<ToolMaterials> findMaterials(CraftingInput input) {
        List<ItemStack> parts = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        if (parts.size() != 2) return Optional.empty();
        return combine(parts.getFirst(), parts.getLast()).or(() -> combine(parts.getLast(), parts.getFirst()));
    }

    private Optional<ToolMaterials> combine(ItemStack head, ItemStack rod) {
        Optional<Material> headMaterial = materialOf(head, headForm).filter(tool.properties().allowsHead());
        Optional<Material> rodMaterial = materialOf(rod, ROD);
        return headMaterial
                .filter(material -> rod.is(rodsFor(material)))
                .flatMap(material -> rodMaterial.map(handle -> new ToolMaterials(material, handle)));
    }

    private static Optional<Material> materialOf(ItemStack stack, MaterialForm form) {
        return MaterialItemLookup.contentOf(stack).filter(content -> content.form().equals(form)).map(Content::material);
    }

    /** Every material asks for a certain handle, often a whole group such as "any wood or plastic". */
    private static TagKey<Item> rodsFor(Material head) {
        return TagKey.create(Registries.ITEM, MaterialItemTags.tagOf(ROD, head.handleMaterial()));
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return GTTools.ASSEMBLY_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ToolAssemblyRecipe> {
        private static final MapCodec<ToolAssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(ToolCodecs.TOOL.fieldOf("tool").forGetter(recipe -> recipe.tool))
                        .apply(instance, ToolAssemblyRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ToolAssemblyRecipe> STREAM_CODEC =
                ToolCodecs.TOOL_STREAM.map(ToolAssemblyRecipe::new, recipe -> recipe.tool);

        @Override
        public MapCodec<ToolAssemblyRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ToolAssemblyRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
