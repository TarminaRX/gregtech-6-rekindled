package gregtech.cover;

import gregtech.pipe.ConnectorBlock;
import gregtech.pipe.item.ItemPipeBlock;
import gregtech.registry.GTTechnology;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where covers fit on hoppers and item pipes. */
@ExtendWith(EphemeralTestServerProvider.class)
class TransportCoversTest {
    private static final int ITEM_FILTER = 1023;

    private static ItemStack filter() {
        return GTTechnology.get(ITEM_FILTER).toStack();
    }

    @Test
    void hoppersOnlyTakeThemOnTop(MinecraftServer server) {
        CoverSite.on(server, site -> {
            BlockEntity hopper = site.place(site.center(), "hopper/steel");
            for (Direction side : Direction.values()) assertEquals(side == Direction.UP, Covers.install(hopper, side, filter()));
        });
    }

    @Test
    void filtersDoNotFitBetweenItemPipes(MinecraftServer server) {
        CoverSite.on(server, site -> {
            Level level = site.site().level;
            BlockEntity pipe = site.place(site.center(), "item_pipe/brass/medium");
            assertTrue(Covers.install(pipe, Direction.EAST, filter()));
            site.place(site.center().east(), "item_pipe/brass/medium");
            site.place(site.center().west(), "item_pipe/brass/medium");
            assertFalse(Covers.install(pipe, Direction.WEST, filter()));
            ItemPipeBlock block = (ItemPipeBlock) pipe.getBlockState().getBlock();
            assertFalse(block.connect(level, site.center(), Direction.EAST));
            assertTrue(block.connect(level, site.center(), Direction.WEST));
            assertTrue(ConnectorBlock.isConnected(level.getBlockState(site.center().west()), Direction.EAST));
        });
    }
}
