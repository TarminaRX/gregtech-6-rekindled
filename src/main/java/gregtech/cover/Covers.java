package gregtech.cover;

import gregtech.registry.GTCovers;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The covers on the six sides of a block.
 *
 * <p>They are attached to its block entity, which knows nothing about them. A block without covers has no such object, so
 * it costs nothing.
 */
public final class Covers {
    private static final Direction[] SIDES = Direction.values();
    private static final String SIDES_TAG = "sides";
    private static final String STOPPED_TAG = "stopped";

    private final BlockEntity host;
    private final CoverSide[] sides = new CoverSide[SIDES.length];
    private boolean stopped;
    private boolean hasNews;
    /** Whether a {@link CoverTicker} has this in its list. */
    boolean isTicking;

    private Covers(BlockEntity host) {
        this.host = host;
    }

    /** The covers of a block, or null if it has none. */
    public static @Nullable Covers of(@Nullable BlockEntity block) {
        return block == null ? null : block.getExistingDataOrNull(GTCovers.COVERS.get());
    }

    /** The cover on a side of a block, or null if there is none. */
    public static @Nullable CoverSide at(@Nullable BlockEntity block, @Nullable Direction side) {
        Covers covers = side == null ? null : of(block);
        return covers == null ? null : covers.at(side);
    }

    public @Nullable CoverSide at(Direction side) {
        return sides[side.ordinal()];
    }

    public BlockEntity host() {
        return host;
    }

    public boolean isStopped() {
        return stopped;
    }

    boolean isEmpty() {
        for (CoverSide side : sides) if (side != null) return false;
        return true;
    }

    /** The items of all covers. */
    List<ItemStack> stacks() {
        return Arrays.stream(sides).filter(Objects::nonNull).map(CoverSide::stack).toList();
    }

    boolean ticks() {
        for (CoverSide side : sides) if (side != null && side.cover().ticks()) return true;
        return false;
    }

    /** Whether they still hang on a block in the world. */
    boolean isPresent() {
        return !host.isRemoved() && of(host) == this;
    }

    // Placing and removing

    /** Whether an item would stay as a cover on a side. Nothing changes yet. */
    public static boolean canInstall(BlockEntity block, Direction side, ItemStack stack) {
        return prepare(block, side, stack, GTCovers.find(stack)) != null;
    }

    /** Puts a cover on a side, if there is none and it is good for anything there. The stack stays as it is. */
    public static boolean install(BlockEntity block, Direction side, ItemStack stack) {
        return install(block, side, stack, GTCovers.find(stack));
    }

    static boolean install(BlockEntity block, Direction side, ItemStack stack, @Nullable Cover cover) {
        CoverSide placed = prepare(block, side, stack, cover);
        if (placed == null) return false;
        Covers covers = placed.covers();
        covers.sides[side.ordinal()] = placed;
        if (of(block) == null) block.setData(GTCovers.COVERS, covers);
        placed.cover().onPlaced(placed);
        covers.onChanged();
        return true;
    }

    private static @Nullable CoverSide prepare(BlockEntity block, Direction side, ItemStack stack, @Nullable Cover cover) {
        if (cover == null || !CoverHosts.allows(block, side, cover)) return null;
        Covers present = of(block);
        if (present != null && present.at(side) != null) return null;
        CoverSide placed = new CoverSide(present == null ? new Covers(block) : present, side, cover, stack.copyWithCount(1), 0, 0);
        return cover.fits(placed) ? placed : null;
    }

    /** Takes a cover off, and returns its item, or an empty stack if there was none. */
    public ItemStack remove(Direction side) {
        CoverSide removed = at(side);
        if (removed == null) return ItemStack.EMPTY;
        removed.cover().onRemoved(removed);
        sides[side.ordinal()] = null;
        onChanged();
        return removed.stack();
    }

    private void onChanged() {
        save();
        sync();
        // Clients have to hear that nothing is left before it is gone, or they would go on drawing the last one.
        if (isEmpty()) host.removeData(GTCovers.COVERS);
        host.invalidateCapabilities();
        if (host.getLevel() instanceof ServerLevel level) {
            CoverTicker.add(level, this);
            level.updateNeighborsAt(host.getBlockPos(), host.getBlockState().getBlock());
        }
    }

    void save() {
        host.setChanged();
    }

    void sync() {
        host.syncData(GTCovers.COVERS);
    }

    // Working

    void setStopped(boolean stopped) {
        if (this.stopped == stopped) return;
        this.stopped = stopped;
        save();
        for (CoverSide side : sides) if (side != null) side.cover().onStopped(side, stopped);
    }

    void beforeBlock(long time) {
        for (CoverSide side : sides) if (side != null && side.cover().ticks()) side.cover().beforeBlock(side, time);
        hasNews = false;
    }

    void afterBlock(long time) {
        for (CoverSide side : sides) if (side != null && side.cover().ticks()) side.cover().afterBlock(side, time);
    }

    /** Whether a block next to this one has changed since the last tick. */
    boolean hasNews() {
        return hasNews;
    }

    void onNeighbourChanged() {
        hasNews = true;
        for (CoverSide side : sides) if (side != null) side.cover().onNeighbourChanged(side);
    }

    // Saving and sending

    CompoundTag write(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (stopped) tag.putBoolean(STOPPED_TAG, true);
        ListTag list = new ListTag();
        for (CoverSide side : sides) {
            if (side == null) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("side", (byte) side.side().ordinal());
            entry.put("item", side.stack().save(registries));
            if (side.design() != 0) entry.putInt("design", side.design());
            if (side.value() != 0) entry.putInt("value", side.value());
            list.add(entry);
        }
        tag.put(SIDES_TAG, list);
        return tag;
    }

    /** Covers whose item no longer exists are left out. */
    static Covers read(BlockEntity host, CompoundTag tag, HolderLookup.Provider registries) {
        Covers covers = new Covers(host);
        covers.stopped = tag.getBoolean(STOPPED_TAG);
        for (Tag element : tag.getList(SIDES_TAG, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            int side = entry.getByte("side");
            if (side < 0 || side >= SIDES.length) continue;
            covers.put(SIDES[side], ItemStack.parseOptional(registries, entry.getCompound("item")), entry.getInt("design"), entry.getInt("value"));
        }
        return covers;
    }

    private void put(Direction side, ItemStack stack, int design, int value) {
        Cover cover = GTCovers.find(stack);
        if (cover != null) sides[side.ordinal()] = new CoverSide(this, side, cover, stack, design, value);
    }

    /** Hangs up what was in the item of a block that has just been placed. */
    static void restore(BlockEntity host, CompoundTag tag) {
        Covers covers = read(host, tag, host.getLevel().registryAccess());
        if (covers.isEmpty()) return;
        host.setData(GTCovers.COVERS, covers);
        covers.onChanged();
        if (host.getLevel() instanceof ServerLevel level) CoverTicker.announceAgain(level, covers);
    }

    /** Chunks report their covers when they are loaded, see {@link CoverTicker}. */
    public static final class Serializer implements IAttachmentSerializer<CompoundTag, Covers> {
        @Override
        public Covers read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider registries) {
            Covers covers = Covers.read((BlockEntity) holder, tag, registries);
            // Structures and commands read into blocks that are in the world already.
            if (covers.host.getLevel() instanceof ServerLevel level) CoverTicker.add(level, covers);
            return covers;
        }

        @Override
        public @Nullable CompoundTag write(Covers covers, HolderLookup.Provider registries) {
            return covers.isEmpty() ? null : covers.write(registries);
        }
    }

    /** Clients get a new object every time, because other threads may be drawing the old one. */
    public static final class SyncHandler implements AttachmentSyncHandler<Covers> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, Covers covers, boolean initialSync) {
            for (CoverSide side : covers.sides) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, side == null ? ItemStack.EMPTY : side.stack());
                if (side == null) continue;
                buffer.writeVarInt(side.design());
                buffer.writeVarInt(side.value());
            }
        }

        @Override
        public @Nullable Covers read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable Covers previous) {
            BlockEntity host = (BlockEntity) holder;
            Covers covers = new Covers(host);
            for (Direction side : SIDES) {
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
                if (!stack.isEmpty()) covers.put(side, stack, buffer.readVarInt(), buffer.readVarInt());
            }
            if (host.getLevel() != null) {
                host.getLevel().sendBlockUpdated(host.getBlockPos(), host.getBlockState(), host.getBlockState(), Block.UPDATE_IMMEDIATE);
            }
            return covers.isEmpty() ? null : covers;
        }
    }
}
