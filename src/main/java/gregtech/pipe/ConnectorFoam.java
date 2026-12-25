package gregtech.pipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gregtech.block.building.BuildingKind;
import gregtech.registry.GTBuildingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * Construction foam around a pipe, a wire or an axle.
 *
 * <p>It is attached to the block entity, which knows nothing about it, so whatever has no foam pays nothing for it. What
 * is inside goes on working, and leaking, as if it was not there.
 *
 * @param isDry   whether it is a solid block now
 * @param isOwned whether only the owner may touch it once it is dry
 * @param owner   empty on items, where the next one who places it becomes the owner
 */
public record ConnectorFoam(DyeColor color, boolean isDry, boolean isOwned, Optional<UUID> owner) {
    public static final Codec<ConnectorFoam> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DyeColor.CODEC.fieldOf("color").forGetter(ConnectorFoam::color),
            Codec.BOOL.optionalFieldOf("dry", false).forGetter(ConnectorFoam::isDry),
            Codec.BOOL.optionalFieldOf("owned", false).forGetter(ConnectorFoam::isOwned),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(ConnectorFoam::owner)).apply(instance, ConnectorFoam::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConnectorFoam> STREAM_CODEC = StreamCodec.composite(
            DyeColor.STREAM_CODEC, ConnectorFoam::color, ByteBufCodecs.BOOL, ConnectorFoam::isDry, ByteBufCodecs.BOOL, ConnectorFoam::isOwned,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), ConnectorFoam::owner, ConnectorFoam::new);

    /** Tells clients that there is none any more. They have to hear that before it is gone. */
    private static final ConnectorFoam GONE = new ConnectorFoam(DyeColor.WHITE, false, false, Optional.empty());

    /** The foam at a place, or null if there is none. Any thread may ask, light for example has its own. */
    public static @Nullable ConnectorFoam at(BlockGetter level, BlockPos pos) {
        return FoamedConnectors.find(level, pos);
    }

    static @Nullable ConnectorFoam of(@Nullable BlockEntity block) {
        return block == null ? null : block.getExistingDataOrNull(GTBuildingBlocks.CONNECTOR_FOAM.get());
    }

    static boolean isDryAt(BlockGetter level, BlockPos pos) {
        ConnectorFoam foam = at(level, pos);
        return foam != null && foam.isDry;
    }

    /** Whether somebody may use tools or covers on whatever is there. Clients know the answer as well. */
    public static boolean mayUse(BlockGetter level, BlockPos pos, @Nullable Player player) {
        ConnectorFoam foam = at(level, pos);
        return foam == null || !foam.isOwned || !foam.isDry || foam.owner.isEmpty()
                || player != null && foam.owner.get().equals(player.getUUID());
    }

    /** Puts foam on a block or changes it, or takes it off if it is null. On the server only. */
    static boolean set(Level level, BlockPos pos, @Nullable ConnectorFoam foam) {
        BlockEntity block = level.getBlockEntity(pos);
        if (block == null) return false;
        block.setData(GTBuildingBlocks.CONNECTOR_FOAM, foam == null ? GONE : foam);
        block.syncData(GTBuildingBlocks.CONNECTOR_FOAM);
        if (foam == null) block.removeData(GTBuildingBlocks.CONNECTOR_FOAM);
        FoamedConnectors.onChanged(level, block, foam);
        if (foam != null && level instanceof ServerLevel serverLevel) FoamedConnectors.announceAgain(serverLevel, block);
        return true;
    }

    float resistance() {
        return (isDry ? BuildingKind.FOAM : BuildingKind.FRESH_FOAM).resistance(false);
    }

    ConnectorFoam dried() {
        return new ConnectorFoam(color, true, isOwned, owner);
    }

    ConnectorFoam ownedBy(@Nullable Player player) {
        return new ConnectorFoam(color, isDry, isOwned, isOwned && player != null ? Optional.of(player.getUUID()) : Optional.empty());
    }

    /** Chunks report their foam when they are loaded, see {@link FoamedConnectors}. */
    public static final class Serializer implements IAttachmentSerializer<Tag, ConnectorFoam> {
        @Override
        public ConnectorFoam read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider registries) {
            ConnectorFoam foam = CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
            FoamedConnectors.onRead((BlockEntity) holder, foam);
            return foam;
        }

        @Override
        public @Nullable Tag write(ConnectorFoam foam, HolderLookup.Provider registries) {
            return foam == GONE ? null : CODEC.encodeStart(NbtOps.INSTANCE, foam).getOrThrow();
        }
    }

    /** Clients draw the block anew, and light it anew if the foam has dried or is gone. */
    public static final class SyncHandler implements AttachmentSyncHandler<ConnectorFoam> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, ConnectorFoam foam, boolean initialSync) {
            buffer.writeBoolean(foam != GONE);
            if (foam != GONE) STREAM_CODEC.encode(buffer, foam);
        }

        @Override
        public @Nullable ConnectorFoam read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable ConnectorFoam previous) {
            ConnectorFoam foam = buffer.readBoolean() ? STREAM_CODEC.decode(buffer) : null;
            BlockEntity block = (BlockEntity) holder;
            if (block.getLevel() != null) {
                FoamedConnectors.onChanged(block.getLevel(), block, foam);
                block.getLevel().sendBlockUpdated(block.getBlockPos(), block.getBlockState(), block.getBlockState(), Block.UPDATE_IMMEDIATE);
            }
            return foam;
        }
    }
}
