package gregtech.cover;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knows all covers of a level and lets them work. Blocks without covers never appear here.
 *
 * <p>Covers go before their blocks, as in the original.
 */
@EventBusSubscriber(modid = "gregtech")
public final class CoverTicker {
    private static final Map<ServerLevel, CoverTicker> BY_LEVEL = new HashMap<>();

    private final Long2ObjectOpenHashMap<Covers> byPosition = new Long2ObjectOpenHashMap<>();
    private final List<Covers> ticking = new ArrayList<>();
    private final List<Covers> toAnnounce = new ArrayList<>();

    private CoverTicker() {}

    /** Has to be called whenever there are other covers on a block. */
    static void add(ServerLevel level, Covers covers) {
        CoverTicker ticker = BY_LEVEL.computeIfAbsent(level, key -> new CoverTicker());
        long pos = covers.host().getBlockPos().asLong();
        if (covers.isEmpty()) ticker.byPosition.remove(pos);
        else ticker.byPosition.put(pos, covers);
        if (covers.isTicking || !covers.ticks()) return;
        covers.isTicking = true;
        ticker.ticking.add(covers);
    }

    /**
     * For covers on a block that has only just been placed. Clients hear of new blocks at the end of a tick, and ignore
     * covers of blocks that they do not know.
     */
    static void announceAgain(ServerLevel level, Covers covers) {
        BY_LEVEL.computeIfAbsent(level, key -> new CoverTicker()).toAnnounce.add(covers);
    }

    @SubscribeEvent
    static void afterBlocks(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.tickRateManager().runsNormally()) tickAfterBlocks(level, level.getGameTime());
        CoverTicker ticker = BY_LEVEL.get(level);
        if (ticker == null || ticker.toAnnounce.isEmpty()) return;
        for (Covers covers : ticker.toAnnounce) if (covers.isPresent()) covers.sync();
        ticker.toAnnounce.clear();
    }

    /** One tick of all covers. The original counts since the start of the server, but any clock will do. */
    public static void tick(ServerLevel level, long time) {
        CoverTicker ticker = BY_LEVEL.get(level);
        if (ticker != null) ticker.tickAll(level, time);
    }

    /** The second half of the tick, for covers that look at what their block did. */
    public static void tickAfterBlocks(ServerLevel level, long time) {
        CoverTicker ticker = BY_LEVEL.get(level);
        if (ticker == null) return;
        for (int i = 0; i < ticker.ticking.size(); i++) {
            Covers covers = ticker.ticking.get(i);
            if (covers.isPresent() && level.shouldTickBlocksAt(ChunkPos.asLong(covers.host().getBlockPos()))) covers.afterBlock(time);
        }
    }

    private void tickAll(ServerLevel level, long time) {
        boolean someAreGone = false;
        // New ones can appear at the end meanwhile.
        for (int i = 0; i < ticking.size(); i++) {
            Covers covers = ticking.get(i);
            if (!covers.ticks() || !covers.isPresent()) {
                covers.isTicking = false;
                someAreGone = true;
            } else if (level.shouldTickBlocksAt(ChunkPos.asLong(covers.host().getBlockPos()))) {
                covers.beforeBlock(time);
            }
        }
        if (someAreGone) ticking.removeIf(covers -> !covers.isTicking);
    }

    private @Nullable Covers find(BlockPos pos) {
        Covers covers = byPosition.get(pos.asLong());
        if (covers == null || covers.isPresent()) return covers;
        byPosition.remove(pos.asLong());
        return null;
    }

    /** Before the pipes, which go before everything else. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onTick(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) tick(level, level.getGameTime());
    }

    @SubscribeEvent
    static void onNeighbourChanged(BlockEvent.NeighborNotifyEvent event) {
        CoverTicker ticker = event.getLevel() instanceof ServerLevel level ? BY_LEVEL.get(level) : null;
        if (ticker == null || ticker.byPosition.isEmpty()) return;
        // This also forgets a block that is gone now.
        ticker.find(event.getPos());
        for (Direction side : event.getNotifiedSides()) {
            Covers covers = ticker.find(event.getPos().relative(side));
            if (covers != null) covers.onNeighbourChanged();
        }
    }

    @SubscribeEvent
    static void onStep(VanillaGameEvent event) {
        if (event.getCause() == null || !event.getVanillaEvent().is(GameEvent.STEP.key()) || !(event.getLevel() instanceof ServerLevel level)) return;
        CoverTicker ticker = BY_LEVEL.get(level);
        if (ticker == null) return;
        Covers covers = ticker.find(event.getCause().getOnPos());
        CoverSide top = covers == null ? null : covers.at(Direction.UP);
        if (top != null) top.cover().onStep(top, event.getCause());
    }

    @SubscribeEvent
    static void onChunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (BlockEntity block : chunk.getBlockEntities().values()) {
            Covers covers = Covers.of(block);
            if (covers != null) add(level, covers);
        }
    }

    @SubscribeEvent
    static void onChunkUnloaded(ChunkEvent.Unload event) {
        CoverTicker ticker = event.getLevel() instanceof ServerLevel level ? BY_LEVEL.get(level) : null;
        if (ticker == null || !(event.getChunk() instanceof LevelChunk chunk)) return;
        chunk.getBlockEntities().keySet().forEach(pos -> ticker.byPosition.remove(pos.asLong()));
    }

    @SubscribeEvent
    static void onLevelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
    }
}
