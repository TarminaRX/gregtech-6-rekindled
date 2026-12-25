package gregtech.block.building;

import gregtech.registry.GTBuildingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** The colour and the owner of foam. Clients know both, so that they do not show cracks to others. */
public final class OwnedFoamBlockEntity extends BlockEntity {
    private static final String COLOR = "color";
    private static final String OWNER = "owner";

    private DyeColor color = DyeColor.WHITE;
    private @Nullable UUID owner;

    public OwnedFoamBlockEntity(BlockPos pos, BlockState state) {
        super(GTBuildingBlocks.OWNED_FOAM_ENTITY.get(), pos, state);
    }

    void set(DyeColor color, @Nullable UUID owner) {
        this.color = color;
        this.owner = owner;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public DyeColor color() {
        return color;
    }

    boolean belongsTo(Player player) {
        return owner == null || owner.equals(player.getUUID());
    }

    void saveColor(CompoundTag tag) {
        tag.putString(COLOR, color.getName());
    }

    static DyeColor readColor(CompoundTag tag) {
        return DyeColor.byName(tag.getString(COLOR), DyeColor.WHITE);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveColor(tag);
        if (owner != null) tag.putUUID(OWNER, owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        color = readColor(tag);
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }
}
