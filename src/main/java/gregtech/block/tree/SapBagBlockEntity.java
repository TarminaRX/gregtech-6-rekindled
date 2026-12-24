package gregtech.block.tree;

import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds one stack of resin. As in the original, whatever does not fit is lost. */
public final class SapBagBlockEntity extends BlockEntity {
    private static final String CONTENTS_TAG = "contents";

    private ItemStack contents = ItemStack.EMPTY;

    public SapBagBlockEntity(BlockPos pos, BlockState state) {
        super(GTTrees.SAP_BAG_ENTITY.get(), pos, state);
    }

    ItemStack contents() {
        return contents;
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        Direction side = state.getValue(SapBagBlock.FACING);
        BlockPos tree = pos.relative(side);
        BlockState hole = level.getBlockState(tree);
        if (!hole.is(GTTrees.RUBBER_RESIN_HOLE.get()) || !ResinHoleBlock.hasResinAt(hole, side.getOpposite())) return;
        level.setBlock(tree, hole.setValue(ResinHoleBlock.HAS_RESIN, false), Block.UPDATE_ALL);
        if (contents.isEmpty()) setContents(GTTrees.RUBBER_RESIN.toStack());
        else if (contents.getCount() < contents.getMaxStackSize()) setContents(contents.copyWithCount(contents.getCount() + 1));
    }

    void emptyInto(Player player) {
        if (contents.isEmpty()) return;
        ItemStack rest = contents.copy();
        player.getInventory().add(rest);
        setContents(rest);
    }

    void dropContents() {
        if (level != null) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), contents);
        contents = ItemStack.EMPTY;
    }

    private void setContents(ItemStack stack) {
        contents = stack;
        setChanged();
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(SapBagBlock.FULL, !stack.isEmpty()), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!contents.isEmpty()) tag.put(CONTENTS_TAG, contents.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        contents = ItemStack.parseOptional(registries, tag.getCompound(CONTENTS_TAG));
    }
}
