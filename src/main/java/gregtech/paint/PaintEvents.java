package gregtech.paint;

import gregtech.GregTech;
import gregtech.registry.GTPaint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps track of painted blocks that come and go. Does nothing at all until there is paint somewhere. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class PaintEvents {
    private static final class InLevel {
        /** Clients hear of new blocks at the end of a tick, and ignore paint on blocks that they do not know. */
        final List<BlockEntity> toAnnounce = new ArrayList<>();
        /** A player breaks a block before it drops anything, so its paint has to wait. Only for this tick. */
        final Map<BlockPos, ChunkPaints.Entry> justBroken = new HashMap<>();
    }

    private static final Map<ServerLevel, InLevel> BY_LEVEL = new HashMap<>();

    private PaintEvents() {}

    static void announceAgain(ServerLevel level, BlockEntity block) {
        BY_LEVEL.computeIfAbsent(level, key -> new InLevel()).toAnnounce.add(block);
    }

    /** The paint of a block without a block entity that is about to drop, or has just been broken. */
    static @Nullable Paint paintOfDrop(ServerLevel level, BlockPos pos, Block block) {
        if (!ChunkPaints.isUsed()) return null;
        ChunkPaints.Entry entry = ChunkPaints.find(level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4), pos);
        InLevel here = BY_LEVEL.get(level);
        if (entry == null && here != null) entry = here.justBroken.remove(pos);
        return entry != null && entry.block() == block ? entry.paint() : null;
    }

    @SubscribeEvent
    static void onBlockChanged(NeighborNotifyEvent event) {
        if (!ChunkPaints.isUsed() || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        ChunkPaints.Entry entry = ChunkPaints.find(chunk, pos);
        if (entry == null || level.getBlockState(pos).is(entry.block())) return;
        ChunkPaints.set(chunk, pos, null);
        BY_LEVEL.computeIfAbsent(level, key -> new InLevel()).justBroken.put(pos.immutable(), entry);
    }

    @SubscribeEvent
    static void afterTick(LevelTickEvent.Post event) {
        InLevel here = event.getLevel() instanceof ServerLevel level ? BY_LEVEL.remove(level) : null;
        if (here == null) return;
        for (BlockEntity block : here.toAnnounce) if (!block.isRemoved() && Painting.of(block) != null) block.syncData(GTPaint.PAINT);
    }

    @SubscribeEvent
    static void onChunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) ChunkPaints.forget(event.getChunk().getPos());
    }

    @SubscribeEvent
    static void onChunkUnloaded(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) ChunkPaints.forget(event.getChunk().getPos());
    }

    @SubscribeEvent
    static void onLevelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
        else ChunkPaints.forgetAll();
    }
}
