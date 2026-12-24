package gregtech;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;

import java.lang.reflect.Method;

/** Gives the test server a world. By default it has none, because creating one takes time. */
public final class TestLevels {
    private TestLevels() {}

    /** An overworld without any chunks. All tests share it. */
    public static ServerLevel overworld(MinecraftServer server) {
        return server.submit(() -> {
            if (server.overworld() == null) createLevels(server);
            return server.overworld();
        }).join();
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
