package gregtech;

import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class RestingServerTest {
    private static final int MILLISECONDS = 200;

    /** Without a rest it would be millions. */
    @Test
    void theServerDoesNotRaceThroughItsTicks(MinecraftServer server) throws InterruptedException {
        int before = server.getTickCount();
        Thread.sleep(MILLISECONDS);
        int ticks = server.getTickCount() - before;
        assertTrue(ticks > 0 && ticks <= 2 * MILLISECONDS, ticks + " ticks in " + MILLISECONDS + " ms");
    }
}
