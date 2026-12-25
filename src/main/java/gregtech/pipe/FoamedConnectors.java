package gregtech.pipe;

import gregtech.GregTech;
import gregtech.registry.GTBuildingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Knows where in each level there is foam around something, and lets it dry.
 *
 * <p>Block entities have the truth, but light is worked out on threads that cannot see them. Most levels have no foam at
 * all, so asking costs next to nothing.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class FoamedConnectors {
    /** One in so many per tick. */
    private static final int DRYING_CHANCE = 5900;

    /** The block entity says whether this is still true, because nobody tells when it is gone. */
    private record Entry(BlockEntity block, ConnectorFoam foam) {}

    private static final class InLevel {
        final Map<Long, Entry> all = new ConcurrentHashMap<>();
        /** What still has to dry. Only used by the server's thread. */
        final Map<Long, Entry> fresh = new ConcurrentHashMap<>();
        /** Clients hear of new blocks at the end of a tick, and ignore foam on blocks that they do not know. */
        final List<BlockEntity> toAnnounce = new ArrayList<>();
    }

    private static final Map<Level, InLevel> BY_LEVEL = new ConcurrentHashMap<>();
    /** Whether this game has seen any foam yet. */
    private static volatile boolean isUsed;

    private FoamedConnectors() {}

    static @Nullable ConnectorFoam find(BlockGetter getter, BlockPos pos) {
        if (!isUsed) return null;
        Level level = getter instanceof Level whole ? whole : getter instanceof LevelChunk chunk ? chunk.getLevel() : null;
        // Parts of a world, as for drawing a chunk, bring their own block entities.
        if (level == null) return ConnectorFoam.of(getter.getBlockEntity(pos));
        InLevel foams = BY_LEVEL.get(level);
        if (foams == null || foams.all.isEmpty()) return null;
        long key = pos.asLong();
        Entry entry = foams.all.get(key);
        if (entry == null) return null;
        if (!entry.block.isRemoved()) return entry.foam;
        foams.all.remove(key, entry);
        return null;
    }

    static void onChanged(Level level, BlockEntity block, @Nullable ConnectorFoam foam) {
        BlockPos pos = block.getBlockPos();
        boolean wasDry = ConnectorFoam.isDryAt(level, pos);
        note(level, block, foam);
        if (wasDry != (foam != null && foam.isDry())) relight(level, pos);
    }

    /** Tells clients once more at the end of this tick, in case the block has only just been placed. */
    static void announceAgain(ServerLevel level, BlockEntity block) {
        BY_LEVEL.computeIfAbsent(level, key -> new InLevel()).toAnnounce.add(block);
    }

    private static void note(Level level, BlockEntity block, @Nullable ConnectorFoam foam) {
        isUsed = true;
        InLevel foams = BY_LEVEL.computeIfAbsent(level, key -> new InLevel());
        long key = block.getBlockPos().asLong();
        foams.fresh.remove(key);
        if (foam == null) {
            foams.all.remove(key);
            return;
        }
        Entry entry = new Entry(block, foam);
        foams.all.put(key, entry);
        if (!foam.isDry() && !level.isClientSide) foams.fresh.put(key, entry);
    }

    /** What a level does by itself when a block changes, but the block is still the same one. */
    private static void relight(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        chunk.getSkyLightSources().update(chunk, SectionPos.sectionRelative(pos.getX()), pos.getY(), SectionPos.sectionRelative(pos.getZ()));
        level.getChunkSource().getLightEngine().checkBlock(pos);
    }

    /** Called when foam is read from a file. */
    static void onRead(BlockEntity block, ConnectorFoam foam) {
        isUsed = true;
        // Chunks that are being loaded report later. Structures and commands read into blocks that are in the world already.
        if (block.getLevel() instanceof ServerLevel level) onChanged(level, block, foam);
    }

    @SubscribeEvent
    static void onChunkLoaded(ChunkEvent.Load event) {
        if (!isUsed || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (BlockEntity block : chunk.getBlockEntities().values()) {
            ConnectorFoam foam = ConnectorFoam.of(block);
            // The light in it was saved with the chunk.
            if (foam != null) note(chunk.getLevel(), block, foam);
        }
    }

    @SubscribeEvent
    static void onChunkUnloaded(ChunkEvent.Unload event) {
        InLevel foams = event.getLevel() instanceof Level level ? BY_LEVEL.get(level) : null;
        if (foams == null || foams.all.isEmpty()) return;
        ChunkPos chunk = event.getChunk().getPos();
        for (Map<Long, Entry> entries : List.of(foams.all, foams.fresh)) {
            entries.values().removeIf(entry -> entry.block.isRemoved() || new ChunkPos(entry.block.getBlockPos()).equals(chunk));
        }
    }

    @SubscribeEvent
    static void onLevelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) BY_LEVEL.remove(level);
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        if (!isUsed || !(event.getLevel() instanceof ServerLevel level) || BY_LEVEL.get(level) == null) return;
        InLevel foams = BY_LEVEL.get(level);
        for (BlockEntity block : foams.toAnnounce) {
            if (!block.isRemoved() && ConnectorFoam.of(block) != null) block.syncData(GTBuildingBlocks.CONNECTOR_FOAM);
        }
        foams.toAnnounce.clear();
        if (foams.fresh.isEmpty() || !level.tickRateManager().runsNormally()) return;
        for (Entry entry : new ArrayList<>(foams.fresh.values())) {
            BlockPos pos = entry.block.getBlockPos();
            if (entry.block.isRemoved()) foams.fresh.remove(pos.asLong(), entry);
            else if (level.random.nextInt(DRYING_CHANCE) == 0 && level.shouldTickBlocksAt(pos)) ConnectorFoam.set(level, pos, entry.foam.dried());
        }
    }
}
