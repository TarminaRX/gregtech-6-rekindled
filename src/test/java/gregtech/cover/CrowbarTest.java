package gregtech.cover;

import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class CrowbarTest {
    @Test
    void aCrowbarTakesCoversOff(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            site.click(site.center(), Direction.WEST, CoverSite.item("plate/bronze"));
            ServerPlayer player = site.player(CoverSite.tool(GTTools.CROWBAR.get()));
            site.click(site.center(), Direction.EAST, CoverSite.MIDDLE, player);
            assertNotNull(Covers.of(drum));
            assertTrue(site.click(site.center(), Direction.WEST, CoverSite.MIDDLE, player).consumesAction());
            assertNull(Covers.of(drum));
            assertTrue(player.getInventory().contains(CoverSite.item("plate/bronze")));
            assertEquals(100, ToolWear.current(player.getMainHandItem()));
        });
    }

    @Test
    void itReachesTheSidesOfAPipe(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity pipe = site.place(site.center(), "fluid_pipe/medium/bronze");
            Covers.install(pipe, Direction.EAST, CoverSite.item("plate/bronze"));
            site.click(site.center(), Direction.NORTH, new Vec3(0.9, 0.5, 0), site.player(CoverSite.tool(GTTools.CROWBAR.get())));
            assertNull(Covers.of(pipe));
            assertTrue(new ItemStack(GTTools.CROWBAR.get()).is(GTTools.usableAs("crowbar")));
        });
    }
}
