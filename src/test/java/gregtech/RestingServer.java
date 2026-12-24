package gregtech;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

/**
 * Lets the test server rest between its ticks. JUnit finds this by itself and uses it for all tests.
 *
 * <p>The server of the test framework does nothing in its ticks and starts the next one at once. That keeps a processor
 * busy, and after some minutes there have been more ticks than an {@code int} can count, which crashes the server.
 */
public final class RestingServer implements BeforeAllCallback {
    private static final long REST_NANOSECONDS = 1_000_000;
    private static final AtomicBoolean RESTS = new AtomicBoolean();

    /** JUnit loads this class outside the game, where there is another event bus that nobody uses. The test is inside. */
    @Override
    public void beforeAll(ExtensionContext context) throws ReflectiveOperationException {
        Class.forName(RestingServer.class.getName(), true, context.getRequiredTestClass().getClassLoader()).getMethod("start").invoke(null);
    }

    public static void start() {
        if (RESTS.getAndSet(true)) return;
        // Whoever gives the server something to do wakes it up right away.
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, event -> LockSupport.parkNanos(REST_NANOSECONDS));
    }
}
