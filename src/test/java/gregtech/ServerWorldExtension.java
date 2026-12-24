package gregtech;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

/**
 * Lets tests use the world. Add it after {@link EphemeralTestServerProvider}, whose server has no dimensions.
 *
 * <p>Tests then run on the server thread, like everything that changes a world.
 */
public final class ServerWorldExtension implements InvocationInterceptor {
    @Override
    public void interceptTestMethod(Invocation<Void> invocation, ReflectiveInvocationContext<Method> method,
                                    ExtensionContext context) throws Throwable {
        MinecraftServer server = EphemeralTestServerProvider.grabServer();
        CompletableFuture<Throwable> failure = new CompletableFuture<>();
        server.execute(() -> {
            try {
                if (server.overworld() == null) createDimensions(server);
                invocation.proceed();
                failure.complete(null);
            } catch (Throwable e) {
                failure.complete(e);
            }
        });
        Throwable thrown = failure.get();
        if (thrown != null) throw thrown;
    }

    private static void createDimensions(MinecraftServer server) throws ReflectiveOperationException {
        Method createLevels = MinecraftServer.class.getDeclaredMethod("createLevels", ChunkProgressListener.class);
        createLevels.setAccessible(true);
        createLevels.invoke(server, LoggerChunkProgressListener.create(0));
    }
}
