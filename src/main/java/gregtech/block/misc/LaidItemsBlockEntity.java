package gregtech.block.misc;

import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Knows what lies there. */
public final class LaidItemsBlockEntity extends ShownBlockEntity {
    public static final ModelProperty<ItemStack> SHOWN = new ModelProperty<>();
    private static final String STACK = "stack";

    private ItemStack stack = ItemStack.EMPTY;

    public LaidItemsBlockEntity(BlockPos pos, BlockState state) {
        super(GTMiscBlocks.LAID_ITEMS_ENTITY.get(), pos, state);
    }

    public ItemStack stack() {
        return stack;
    }

    public void setStack(ItemStack stack) {
        this.stack = stack;
        show();
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(SHOWN, stack);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!stack.isEmpty()) tag.put(STACK, stack.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stack = ItemStack.parseOptional(registries, tag.getCompound(STACK));
    }
}
