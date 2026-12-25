package gregtech.machine.storage.shelf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

/** Slots that everybody can see and reach without a screen. */
public abstract class OpenShelfBlockEntity extends BlockEntity {
    /** Tells the model what is in every slot. */
    public static final ModelProperty<List<ItemStack>> SHOWN = new ModelProperty<>();
    private static final String SLOTS_TAG = "slots";
    /** An explosion destroys two of three stacks. */
    private static final int CHANCE_TO_SURVIVE = 3;

    private final class Slots extends ItemStackHandler {
        private final int limit;

        private Slots(int count, int limit) {
            super(count);
            this.limit = limit;
        }

        @Override
        public int getSlotLimit(int slot) {
            return limit;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return OpenShelfBlockEntity.this.fits(stack);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isFixed(getStackInSlot(slot)) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            sendToClients();
        }

        private NonNullList<ItemStack> all() {
            return stacks;
        }
    }

    private final Slots slots;

    protected OpenShelfBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int slotLimit) {
        super(type, pos, state);
        this.slots = new Slots(slots, slotLimit);
    }

    protected abstract boolean fits(ItemStack stack);

    /** Whether only players can take something out. */
    protected boolean isFixed(ItemStack stack) {
        return false;
    }

    public final IItemHandler items() {
        return slots;
    }

    public final List<ItemStack> stacks() {
        return slots.all();
    }

    protected final void set(int slot, ItemStack stack) {
        slots.setStackInSlot(slot, stack);
    }

    /** @return whether anything has changed */
    final boolean take(Player player, int slot) {
        ItemStack stack = slots.getStackInSlot(slot).copy();
        if (stack.isEmpty()) return false;
        int before = stack.getCount();
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack = ItemStack.EMPTY;
        } else {
            player.getInventory().add(stack);
        }
        if (stack.getCount() == before) return false;
        set(slot, stack);
        play(SoundEvents.ITEM_PICKUP, 0.2F);
        return true;
    }

    /** Puts in as much as the slot can hold. */
    final boolean put(Player player, int slot) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty() || !fits(held)) return false;
        ItemStack rest = slots.insertItem(slot, held.copy(), false);
        if (rest.getCount() == held.getCount()) return false;
        held.shrink(held.getCount() - rest.getCount());
        play(SoundEvents.ITEM_PICKUP, 0.2F);
        return true;
    }

    protected final void play(SoundEvent sound, float volume) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1);
    }

    final void explode() {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            if (level.random.nextInt(CHANCE_TO_SURVIVE) != 0) set(slot, ItemStack.EMPTY);
        }
    }

    final void dropAll() {
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), slots.getStackInSlot(slot).copy());
            set(slot, ItemStack.EMPTY);
        }
    }

    private void sendToClients() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(SHOWN, new ArrayList<>(slots.all()));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.put(SLOTS_TAG, slots.serializeNBT(registries));
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        // What is in it is part of the block's model, which has to be built again.
        requestModelDataUpdate();
        sendToClients();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(SLOTS_TAG, slots.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        slots.deserializeNBT(registries, tag.getCompound(SLOTS_TAG));
    }

    @Override
    @SuppressWarnings("deprecation") // Vanilla's block entities override it for the same purpose.
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(SLOTS_TAG);
    }
}
