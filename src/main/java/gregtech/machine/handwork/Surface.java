package gregtech.machine.handwork;

import gregtech.machine.crucible.ItemContents;
import gregtech.material.Material;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * What can be seen in a bowl or on a table: a fluid, a heap of some material, a kind of ground, or a grey heap of something.
 *
 * @param fluid    empty if it is none
 * @param material what the heap is made of, or null
 * @param ground   the block that it looks like, or null
 * @param isThere  false if there is nothing to see
 */
public record Surface(FluidStack fluid, @Nullable Material material, @Nullable Block ground, boolean isThere) {
    public static final Surface NOTHING = new Surface(FluidStack.EMPTY, null, null, false);
    private static final Surface GREY = new Surface(FluidStack.EMPTY, null, null, true);

    private static final String FLUID_TAG = "fluid";
    private static final String MATERIAL_TAG = "material";
    private static final String GROUND_TAG = "ground";

    static Surface of(FluidStack fluid) {
        return fluid.isEmpty() ? NOTHING : new Surface(fluid.copyWithAmount(1), null, null, true);
    }

    /** A heap of the main material. */
    static Surface of(ItemStack stack) {
        if (stack.isEmpty()) return NOTHING;
        Material material = materialOf(stack);
        return material == null ? GREY : new Surface(FluidStack.EMPTY, material, null, true);
    }

    static Surface of(Material material) {
        return new Surface(FluidStack.EMPTY, material, null, true);
    }

    /** Soil looks like itself, and everything unknown like gravel. */
    static Surface asGround(ItemStack stack) {
        if (stack.isEmpty()) return NOTHING;
        Block block = stack.getItem() instanceof BlockItem item ? item.getBlock() : null;
        if (block != null && block.defaultBlockState().is(BlockTags.DIRT)) return ground(block);
        Material material = materialOf(stack);
        if (material != null) return of(material);
        boolean isCube = block != null && block.defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return ground(isCube ? block : Blocks.GRAVEL);
    }

    private static Surface ground(Block block) {
        return new Surface(FluidStack.EMPTY, null, block, true);
    }

    private static @Nullable Material materialOf(ItemStack stack) {
        return MaterialItemLookup.contentOf(stack).map(MaterialItemLookup.Content::material).orElseGet(() -> {
            List<MaterialAmount> contents = ItemContents.of(stack).orElse(List.of());
            return contents.isEmpty() ? null : MaterialCatalog.get().material(contents.getFirst().material());
        });
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!isThere) return tag;
        if (!fluid.isEmpty()) tag.put(FLUID_TAG, fluid.save(registries));
        tag.putString(MATERIAL_TAG, material == null ? "" : material.name());
        if (ground != null) tag.putString(GROUND_TAG, BuiltInRegistries.BLOCK.getKey(ground).toString());
        return tag;
    }

    static Surface load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.isEmpty()) return NOTHING;
        String material = tag.getString(MATERIAL_TAG);
        return new Surface(FluidStack.parseOptional(registries, tag.getCompound(FLUID_TAG)),
                material.isEmpty() ? null : MaterialCatalog.get().material(material),
                tag.contains(GROUND_TAG) ? BuiltInRegistries.BLOCK.get(ResourceLocation.parse(tag.getString(GROUND_TAG))) : null, true);
    }
}
