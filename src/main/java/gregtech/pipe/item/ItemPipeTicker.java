package gregtech.pipe.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lets all item pipes of a level with something inside send it, twice a second and before anything else happens. */
public final class ItemPipeTicker {
    private static final int INTERVAL = 10;
    private static final Map<ServerLevel, ItemPipeTicker> BY_LEVEL = new HashMap<>();

    private final List<ItemPipeBlockEntity> pipes = new ArrayList<>();
    private long time;

    private ItemPipeTicker(long time) {
        this.time = time;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Pre event) -> {
            if (event.getLevel() instanceof ServerLevel level && level.tickRateManager().runsNormally()) tick(level, level.getGameTime());
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel() instanceof ServerLevel level) BY_LEVEL.remove(level);
        });
    }

    private static ItemPipeTicker in(ServerLevel level) {
        return BY_LEVEL.computeIfAbsent(level, key -> new ItemPipeTicker(key.getGameTime()));
    }

    /** Adds a pipe that is not empty. It drops out by itself once it is. */
    static void add(ServerLevel level, ItemPipeBlockEntity pipe) {
        pipe.isTicking = true;
        in(level).pipes.add(pipe);
    }

    /** The time that bandwidth is counted by. */
    static long timeIn(Level level) {
        return level instanceof ServerLevel serverLevel ? in(serverLevel).time : 0;
    }

    public static void tick(ServerLevel level, long time) {
        ItemPipeTicker ticker = in(level);
        ticker.time = time;
        if (time % INTERVAL == 0 && !ticker.pipes.isEmpty()) ticker.sendAll(level);
    }

    private void sendAll(ServerLevel level) {
        // New ones can appear at the end meanwhile.
        for (int i = 0; i < pipes.size(); i++) {
            ItemPipeBlockEntity pipe = pipes.get(i);
            if (!pipe.isRemoved() && level.shouldTickBlocksAt(ChunkPos.asLong(pipe.getBlockPos()))) pipe.send();
        }
        pipes.removeIf(pipe -> {
            pipe.isTicking = !pipe.isRemoved() && !pipe.isEmpty();
            return !pipe.isTicking;
        });
    }
}
