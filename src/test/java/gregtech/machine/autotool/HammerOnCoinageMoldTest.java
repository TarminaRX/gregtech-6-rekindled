package gregtech.machine.autotool;

import gregtech.machine.TestSite;
import gregtech.machine.autotool.HammerBlow.Result;
import gregtech.machine.handwork.CoinageMoldBlock;
import gregtech.machine.handwork.CoinageMoldBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An automatic hammer above an empty mold for coins must not smash it. */
@ExtendWith(EphemeralTestServerProvider.class)
class HammerOnCoinageMoldTest {
    @Test
    void theTopOfAMoldIsAnAnvil(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.place(site.center(), "coinage_mold", CoinageMoldBlockEntity.class);
            assertEquals(Result.MISSED, new HammerBlow(site.level, site.center(), Direction.UP).strike(100_000, 10));
            assertTrue(site.level.getBlockState(site.center()).getBlock() instanceof CoinageMoldBlock);
            assertEquals(Result.HIT, new HammerBlow(site.level, site.center(), Direction.NORTH).strike(100_000, 10));
        });
    }
}
