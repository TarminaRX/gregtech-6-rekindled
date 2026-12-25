package gregtech.paint;

import gregtech.block.building.BuildingKind;
import gregtech.block.building.OwnedFoamBlock;
import gregtech.block.building.OwnedFoamBlockEntity;
import gregtech.paint.Paint.Look;
import gregtech.pipe.ConnectorFoam;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTPaint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import org.jetbrains.annotations.Nullable;

/**
 * Puts paint on blocks and their items, and takes it off again.
 *
 * <p>Paint is attached to the block entity, or to the chunk if there is none, see {@link ChunkPaints}. Neither knows
 * about it, and what is not painted has nothing.
 */
public final class Painting {
    /** Tells clients that there is none any more. They have to hear that before it is gone. */
    private static final Paint GONE = new Paint(0, true);
    /** Whether this game has seen any paint on a block entity yet. Until then nobody has to look for it. */
    private static volatile boolean isUsed;

    private Painting() {}

    // On blocks

    /** The paint at a place, or null if there is none. Threads that draw may ask as well. */
    public static @Nullable Paint at(BlockGetter level, BlockPos pos) {
        if (!isUsed && !ChunkPaints.isUsed()) return null;
        BlockEntity block = level.getBlockEntity(pos);
        if (block != null) return of(block);
        if (!(level instanceof ServerLevel server)) return ChunkPaints.shownAt(pos);
        ChunkPaints.Entry entry = ChunkPaints.find(server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4), pos);
        return entry != null && server.getBlockState(pos).is(entry.block()) ? entry.paint() : null;
    }

    public static @Nullable Paint of(@Nullable BlockEntity block) {
        return isUsed && block != null ? block.getExistingDataOrNull(GTPaint.PAINT.get()) : null;
    }

    /** The colour of paint or foam as RGB, or null if a block looks as always. */
    public static @Nullable Integer colorAt(BlockGetter level, BlockPos pos, BlockState state) {
        Paint paint = at(level, pos);
        if (paint != null) return paint.color();
        ConnectorFoam foam = ConnectorFoam.at(level, pos);
        if (foam != null) return BuildingKind.rgb(foam.color());
        return state.getBlock() instanceof OwnedFoamBlock && level.getBlockEntity(pos) instanceof OwnedFoamBlockEntity owned ? BuildingKind.rgb(owned.color()) : null;
    }

    private static Look lookAt(Level level, BlockPos pos, BlockState state) {
        return look(at(level, pos), colorAt(level, pos, state), state.getBlock());
    }

    private static Look look(@Nullable Paint paint, @Nullable Integer color, Block block) {
        return color == null ? new Look(Paintables.colorOf(block), false) : new Look(color, paint == null || !paint.isBare());
    }

    /** @return whether it looks different now. On the server only */
    public static boolean paint(Level level, BlockPos pos, DyeColor dye) {
        BlockState state = level.getBlockState(pos);
        Paint paint = Paintables.contains(state.getBlock()) ? Paint.coat(lookAt(level, pos, state), dye) : null;
        if (paint == null) return false;
        change(level, pos, state, paint);
        return true;
    }

    /** Takes off all paint. Foam loses its colour, too. */
    public static boolean strip(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!Paintables.contains(state.getBlock()) || !lookAt(level, pos, state).isPainted()) return false;
        boolean isFoam = state.getBlock() instanceof OwnedFoamBlock || ConnectorFoam.at(level, pos) != null;
        change(level, pos, state, isFoam ? new Paint(Paintables.colorOf(state.getBlock()), true) : null);
        return true;
    }

    /** For new foam, which hides the paint, and for old foam, which takes it away. */
    public static void forget(Level level, BlockPos pos) {
        if (at(level, pos) != null) change(level, pos, level.getBlockState(pos), null);
    }

    private static void change(Level level, BlockPos pos, BlockState state, @Nullable Paint paint) {
        set(level, pos, state, paint);
        level.updateNeighborsAt(pos, state.getBlock());
    }

    private static void set(Level level, BlockPos pos, BlockState state, @Nullable Paint paint) {
        BlockEntity block = level.getBlockEntity(pos);
        if (block == null) {
            LevelChunk chunk = level.getChunkAt(pos);
            ChunkPaints.set(chunk, pos, paint == null ? null : new ChunkPaints.Entry(state.getBlock(), paint));
            return;
        }
        isUsed = true;
        block.setData(GTPaint.PAINT, paint == null ? GONE : paint);
        block.syncData(GTPaint.PAINT);
        if (paint == null) block.removeData(GTPaint.PAINT);
        block.setChanged();
    }

    /** Called for every block that comes from an item, before anybody else can see it. */
    public static void onPlaced(Level level, BlockPos pos, ItemStack stack) {
        if (!(level instanceof ServerLevel server)) return;
        Paint paint = stack.get(GTPaint.PAINT_ON_ITEM);
        BlockState state = level.getBlockState(pos);
        if (paint == null) {
            // In case somebody took the last one away without telling.
            if (ChunkPaints.isUsed() && level.getBlockEntity(pos) == null) ChunkPaints.set(server.getChunkAt(pos), pos, null);
            return;
        }
        if (!Paintables.contains(state.getBlock())) return;
        set(level, pos, state, paint);
        BlockEntity block = level.getBlockEntity(pos);
        if (block == null) return;
        // A block entity keeps whatever it does not know from its item.
        block.setComponents(block.components().filter(type -> type != GTPaint.PAINT_ON_ITEM.get()));
        PaintEvents.announceAgain(server, block);
    }

    static void redraw(@Nullable Level level, BlockPos pos) {
        if (level == null) return;
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_IMMEDIATE);
    }

    // On items

    /** The colour of paint or foam on an item as RGB, or null if it looks as always. */
    public static @Nullable Integer colorOf(ItemStack stack) {
        Paint paint = stack.get(GTPaint.PAINT_ON_ITEM);
        if (paint != null) return paint.color();
        ConnectorFoam foam = stack.get(GTBuildingBlocks.FOAM_ON_ITEM);
        if (foam != null) return BuildingKind.rgb(foam.color());
        return stack.is(GTBuildingBlocks.OWNED_FOAM.asItem()) ? OwnedFoamBlock.colorOf(stack) : null;
    }

    public static boolean canPaint(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && Paintables.contains(item.getBlock());
    }

    private static Look lookOf(ItemStack stack) {
        return look(stack.get(GTPaint.PAINT_ON_ITEM), colorOf(stack), ((BlockItem) stack.getItem()).getBlock());
    }

    /** One painted piece, or an empty stack if that changes nothing. */
    public static ItemStack painted(ItemStack stack, DyeColor dye) {
        Paint paint = canPaint(stack) ? Paint.coat(lookOf(stack), dye) : null;
        if (paint == null) return ItemStack.EMPTY;
        ItemStack painted = stack.copyWithCount(1);
        painted.set(GTPaint.PAINT_ON_ITEM, paint);
        return painted;
    }

    /** One piece without paint, or an empty stack if there is none on it. */
    public static ItemStack stripped(ItemStack stack) {
        if (!canPaint(stack) || !lookOf(stack).isPainted()) return ItemStack.EMPTY;
        ItemStack stripped = stack.copyWithCount(1);
        boolean isFoam = stack.is(GTBuildingBlocks.OWNED_FOAM.asItem()) || stack.has(GTBuildingBlocks.FOAM_ON_ITEM);
        if (isFoam) stripped.set(GTPaint.PAINT_ON_ITEM, new Paint(Paintables.colorOf(((BlockItem) stack.getItem()).getBlock()), true));
        else stripped.remove(GTPaint.PAINT_ON_ITEM);
        return stripped;
    }

    /** Puts the paint of a block on its item. */
    public static ItemStack copyPaint(BlockGetter level, BlockPos pos, ItemStack stack) {
        Paint paint = canPaint(stack) ? at(level, pos) : null;
        if (paint != null) stack.set(GTPaint.PAINT_ON_ITEM, paint);
        return stack;
    }

    /** Clients draw the block anew. */
    public static final class SyncHandler implements AttachmentSyncHandler<Paint> {
        @Override
        public void write(RegistryFriendlyByteBuf buffer, Paint paint, boolean initialSync) {
            buffer.writeBoolean(paint != GONE);
            if (paint != GONE) Paint.STREAM_CODEC.encode(buffer, paint);
        }

        @Override
        public @Nullable Paint read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable Paint previous) {
            isUsed = true;
            Paint paint = buffer.readBoolean() ? Paint.STREAM_CODEC.decode(buffer) : null;
            if (holder instanceof BlockEntity block) redraw(block.getLevel(), block.getBlockPos());
            return paint;
        }
    }

    public static final class Serializer implements IAttachmentSerializer<IntTag, Paint> {
        @Override
        public Paint read(IAttachmentHolder holder, IntTag tag, HolderLookup.Provider registries) {
            isUsed = true;
            return Paint.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        }

        @Override
        public @Nullable IntTag write(Paint paint, HolderLookup.Provider registries) {
            return paint == GONE ? null : (IntTag) Paint.CODEC.encodeStart(NbtOps.INSTANCE, paint).getOrThrow();
        }
    }
}
