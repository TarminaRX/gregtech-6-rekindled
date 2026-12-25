package gregtech.machine.storage;

import gregtech.registry.GTStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Remembers who may open a safe: its owner, or the number of the key that fits. */
public final class SafeBlockEntity extends ContainerBlockEntity {
    /** No key has this number. */
    static final long NO_KEY = 0;

    private static final String OWNER = "owner";
    private static final String KEY = "key";

    private @Nullable UUID owner;
    private long key = NO_KEY;

    public SafeBlockEntity(BlockPos pos, BlockState state) {
        super(GTStorage.SAFE_ENTITY.get(), pos, state, ((SafeBlock) state.getBlock()).slots());
    }

    /** Nothing gets in or out without a player. */
    @Override
    public @Nullable IItemHandler automationAccess(@Nullable Direction side) {
        return null;
    }

    private boolean hasLock() {
        return ((SafeBlock) getBlockState().getBlock()).hasLock();
    }

    private boolean isOpen() {
        return getBlockState().getValue(SafeBlock.OPEN);
    }

    /** A mechanical safe belongs to the first one who asks. Clients know the owner, so that they do not show cracks. */
    @Override
    public boolean mayUse(Player player) {
        if (hasLock()) return isOpen();
        if (owner == null && level != null && !level.isClientSide) {
            owner = player.getUUID();
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return owner == null || owner.equals(player.getUUID());
    }

    void open(Player player) {
        createLoot();
        SlotsMenu.open(player, this, SlotsMenu.Layout.SAFE, 0);
    }

    // Keys

    /** The number of the key that fits, or {@link #NO_KEY} if nobody has used one here yet. */
    long key() {
        return key;
    }

    /** For safes that come with a key which lies somewhere else. */
    public void setKey(long key) {
        this.key = key;
        setChanged();
    }

    /** Whether a blank key can become one for this safe. */
    boolean canCopyKey() {
        return hasLock() && isOpen() && key != NO_KEY;
    }

    /** Locks or unlocks it. The first key ever used decides which one that is from then on. */
    boolean turnKey(long number) {
        if (!hasLock() || number == NO_KEY) return false;
        if (key == NO_KEY) setKey(number);
        if (key != number) return false;
        level.setBlockAndUpdate(worldPosition, getBlockState().cycle(SafeBlock.OPEN));
        level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1, 0.25F);
        return true;
    }

    // Contents

    /** Every slot has something. */
    @Override
    protected void fill(ServerLevel level, SeededContainerLoot loot) {
        for (int slot = 0; slot < inventory().getSlots(); slot++) {
            if (inventory().getStackInSlot(slot).isEmpty()) {
                inventory().setStackInSlot(slot, DungeonLoot.rollOne(level, worldPosition, loot.lootTable()));
            }
        }
    }

    @Override
    protected void beforeRemoval() {
        createLoot();
    }

    /** It breaks, but keeps things safe until the end. */
    @Override
    protected void loseToExplosion() {}

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (owner != null) tag.putUUID(OWNER, owner);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) tag.putUUID(OWNER, owner);
        if (key != NO_KEY) tag.putLong(KEY, key);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
        key = tag.getLong(KEY);
    }
}
