package gregtech.pipe;

import gregtech.pipe.flow.PipeFlow;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ticks all fluid pipes of a level in the order of the original: before anything else, and in two turns, like the black
 * and the white squares of a chessboard. Neighbours are never in the same turn, so how fast something flows does not
 * depend on the direction or on which pipe was built first.
 */
public final class FluidPipeTicker {
    private static final Map<ServerLevel, FluidPipeTicker> BY_LEVEL = new HashMap<>();

    private final ServerLevel level;
    private final List<FluidPipeBlockEntity> firstTurn = new ArrayList<>();
    private final List<FluidPipeBlockEntity> secondTurn = new ArrayList<>();
    private final PipeFlow<FluidKind> flow;

    private FluidPipeTicker(ServerLevel level) {
        this.level = level;
        this.flow = new PipeFlow<>(level.random::nextInt);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) tick(level);
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
        });
    }

    /** Adds a pipe that was loaded or built. It drops out by itself once it is gone. */
    static void add(ServerLevel level, FluidPipeBlockEntity pipe) {
        FluidPipeTicker ticker = BY_LEVEL.computeIfAbsent(level, FluidPipeTicker::new);
        (isInFirstTurn(pipe.getBlockPos()) ? ticker.firstTurn : ticker.secondTurn).add(pipe);
    }

    public static void tick(ServerLevel level) {
        FluidPipeTicker ticker = BY_LEVEL.get(level);
        if (ticker == null) return;
        ticker.tick(ticker.firstTurn);
        ticker.tick(ticker.secondTurn);
    }

    /** The original starts with the pipes where an even number of coordinates is even. */
    private static boolean isInFirstTurn(BlockPos pos) {
        return (pos.getX() + pos.getY() + pos.getZ() & 1) == 1;
    }

    private void tick(List<FluidPipeBlockEntity> pipes) {
        long lastChunk = ChunkPos.INVALID_CHUNK_POS;
        boolean isTicking = false;
        boolean someAreGone = false;
        for (int i = 0; i < pipes.size(); i++) {
            FluidPipeBlockEntity pipe = pipes.get(i);
            if (pipe.isRemoved()) {
                someAreGone = true;
                continue;
            }
            // Chunks at the edge of the loaded area stand still. Pipes next to each other mostly share a chunk.
            long chunk = ChunkPos.asLong(pipe.getBlockPos());
            if (chunk != lastChunk) {
                lastChunk = chunk;
                isTicking = level.shouldTickBlocksAt(chunk);
            }
            if (isTicking) pipe.tick(level, flow);
        }
        if (someAreGone) pipes.removeIf(FluidPipeBlockEntity::isRemoved);
    }
}
