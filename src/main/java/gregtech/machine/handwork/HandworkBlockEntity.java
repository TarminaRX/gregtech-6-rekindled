package gregtech.machine.handwork;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * The things on or in a block for work by hand.
 *
 * <p>Clients only learn what it looks like, see {@link #writeLook}. They are told when that changes.
 */
public abstract class HandworkBlockEntity extends BlockEntity {
    private static final String INVENTORY_TAG = "inventory";

    private final ItemStackHandler slots;
    private CompoundTag knownLook = new CompoundTag();

    protected HandworkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slotCount) {
        super(type, pos, state);
        slots = new ItemStackHandler(slotCount) {
            @Override
            protected void onContentsChanged(int slot) {
                contentsChanged();
            }
        };
    }

    /** All of them. Nothing here checks what belongs where. */
    public final ItemStackHandler slots() {
        return slots;
    }

    /** What pipes and hoppers can use on a side, or null if nothing. No side means access without a direction. */
    public abstract @Nullable IItemHandler automationAccess(@Nullable Direction side);

    /** Writes everything that a client needs to draw it. */
    protected abstract void writeLook(CompoundTag tag, HolderLookup.Provider registries);

    protected abstract void readLook(CompoundTag tag, HolderLookup.Provider registries);

    /** Has to be called after every change that a client could see or that has to be saved. */
    protected void contentsChanged() {
        setChanged();
        if (level == null || level.isClientSide) return;
        CompoundTag look = getUpdateTag(level.registryAccess());
        if (look.equals(knownLook)) return;
        knownLook = look;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    protected void dropContents() {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            ItemStack stack = slots.getStackInSlot(slot);
            slots.setStackInSlot(slot, ItemStack.EMPTY);
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(INVENTORY_TAG, slots.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        slots.deserializeNBT(registries, tag.getCompound(INVENTORY_TAG));
    }

    @Override
    public final CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeLook(tag, registries);
        return tag;
    }

    @Override
    public final ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public final void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readLook(tag, registries);
    }

    @Override
    public final void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        readLook(packet.getTag(), registries);
    }
}
