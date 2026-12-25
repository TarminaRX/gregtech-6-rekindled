package gregtech.block.tree;

import gregtech.fluid.FluidContainers;
import gregtech.registry.GTTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Holds one stack of resin and some sap. As in the original, whatever does not fit is lost, and so is the sap when the bag breaks. */
public final class SapBagBlockEntity extends BlockEntity {
    private static final String CONTENTS_TAG = "contents";
    private static final String SAP_TAG = "sap";
    private static final int CAPACITY = 8000;

    private ItemStack contents = ItemStack.EMPTY;
    private final FluidTank sap = new FluidTank(CAPACITY);

    public SapBagBlockEntity(BlockPos pos, BlockState state) {
        super(GTTrees.SAP_BAG_ENTITY.get(), pos, state);
    }

    ItemStack contents() {
        return contents;
    }

    FluidStack sap() {
        return sap.getFluid();
    }

    void tick(Level level, BlockPos pos, BlockState state) {
        Direction side = state.getValue(SapBagBlock.FACING);
        BlockPos tree = pos.relative(side);
        BlockState hole = level.getBlockState(tree);
        if (!(hole.getBlock() instanceof ResinHoleBlock block) || !ResinHoleBlock.hasResinAt(hole, side.getOpposite())) return;
        level.setBlock(tree, hole.setValue(ResinHoleBlock.HAS_RESIN, false), Block.UPDATE_ALL);
        ItemStack resin = block.kind().resin();
        if (contents.isEmpty()) contents = resin;
        else if (ItemStack.isSameItem(contents, resin) && contents.getCount() < contents.getMaxStackSize()) contents.grow(1);
        if (!block.kind().sap().isEmpty()) sap.fill(block.kind().sap(), FluidAction.EXECUTE);
        contentsChanged();
    }

    /** Gives the resin, or fills what the player holds with sap if there is none. */
    void emptyInto(Player player) {
        ItemStack before = contents.copy();
        player.getInventory().add(contents);
        if (contents.getCount() == before.getCount()) {
            FluidContainers.fill(player.getMainHandItem(), sap.getFluid()).ifPresent(filled -> {
                sap.drain(filled.amount(), FluidAction.EXECUTE);
                FluidContainers.replaceHeld(player, InteractionHand.MAIN_HAND, filled.container());
            });
        }
        contentsChanged();
    }

    void dropContents() {
        if (level != null) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), contents);
        contents = ItemStack.EMPTY;
    }

    private void contentsChanged() {
        setChanged();
        boolean isFull = !contents.isEmpty() || !sap.isEmpty();
        if (level != null) level.setBlock(worldPosition, getBlockState().setValue(SapBagBlock.FULL, isFull), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!contents.isEmpty()) tag.put(CONTENTS_TAG, contents.save(registries));
        if (!sap.isEmpty()) tag.put(SAP_TAG, sap.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        contents = ItemStack.parseOptional(registries, tag.getCompound(CONTENTS_TAG));
        sap.readFromNBT(registries, tag.getCompound(SAP_TAG));
    }
}
