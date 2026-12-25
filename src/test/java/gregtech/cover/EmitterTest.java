package gregtech.cover;

import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class EmitterTest {
    @Test
    void itsButtonsSetTheSignal(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity drum = site.place(site.center(), "drum/bronze");
            BlockPos lamp = site.center().north();
            site.site().level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            assertTrue(Covers.install(drum, Direction.NORTH, CoverSite.item("cover/redstone_emitter")));
            assertFalse(site.site().level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT));

            // On the north side, right is where x is low.
            press(site, 0.8, 0.35);
            assertEquals(8, signal(site, Direction.NORTH));
            assertTrue(site.site().level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT));
            press(site, 0.2, 0.35);
            assertEquals(9, signal(site, Direction.NORTH));
            press(site, 0.9, 0.85);
            assertEquals(8, signal(site, Direction.NORTH));
            press(site, 0.1, 0.85);
            assertEquals(9, signal(site, Direction.NORTH));
            press(site, 0.5, 0.6);
            assertEquals(9, signal(site, Direction.NORTH));
            assertEquals(0, signal(site, Direction.EAST));

            assertEquals(0, site.site().level.getDirectSignal(site.center(), Direction.SOUTH));
            site.click(site.center(), Direction.NORTH, CoverSite.tool(GTTools.WIRE_CUTTER.get()));
            assertEquals(9, site.site().level.getDirectSignal(site.center(), Direction.SOUTH));
        });
    }

    private static void press(CoverSite site, double x, double y) {
        site.click(site.center(), Direction.NORTH, new Vec3(x, y, 0), site.player(ItemStack.EMPTY));
    }

    private static int signal(CoverSite site, Direction side) {
        return site.site().level.getSignal(site.center(), side.getOpposite());
    }
}
