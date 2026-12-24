package gregtech;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;

/** Gives the test server a world. By default it has none, because creating one takes time. */
public final class TestLevels {
    private static final Duration LOADING_TIME_LIMIT = Duration.ofSeconds(5);

    private TestLevels() {}

    /** An overworld without any chunks. All tests share it. */
    public static ServerLevel overworld(MinecraftServer server) {
        // Waiting for the server from its own thread would never end.
        if (server.isSameThread()) return getOrCreateOverworld(server);
        return server.submit(() -> getOrCreateOverworld(server)).join();
    }

    /**
     * Makes sure that entities at a place can be found and that planned block ticks happen. The game loads them in its own ticks, which the test server does
     * not have. Only for the server thread.
     */
    public static void loadEntities(ServerLevel level, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        if (isReady(level, chunk)) return;
        level.setChunkForced(chunk.x, chunk.z, true);
        long deadline = System.nanoTime() + LOADING_TIME_LIMIT.toNanos();
        try {
            Field manager = ServerLevel.class.getDeclaredField("entityManager");
            manager.setAccessible(true);
            while (!isReady(level, chunk)) {
                if (System.nanoTime() > deadline) throw new AssertionError("The entities at " + pos + " or the chunks around them do not load");
                level.getChunkSource().tick(() -> true, false);
                level.getServer().pollTask();
                ((PersistentEntitySectionManager<?>) manager.get(level)).tick();
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot load entities", e);
        }
    }

    /** Blocks only tick once the chunks around them are there as well, which can take longer than the entities. */
    private static boolean isReady(ServerLevel level, ChunkPos chunk) {
        return level.areEntitiesLoaded(chunk.toLong()) && level.getChunkSource().isPositionTicking(chunk.toLong());
    }

    private static ServerLevel getOrCreateOverworld(MinecraftServer server) {
        if (server.overworld() == null) createLevels(server);
        return server.overworld();
    }

    private static void createLevels(MinecraftServer server) {
        // Otherwise the server would generate chunks in search of a spawn point.
        server.getWorldData().overworldData().setInitialized(true);
        try {
            Method createLevels = MinecraftServer.class.getDeclaredMethod("createLevels", ChunkProgressListener.class);
            createLevels.setAccessible(true);
            createLevels.invoke(server, LoggerChunkProgressListener.create(0));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot create levels", e);
        }
    }
}
