package gregtech.block.misc.portal;

import gregtech.TestLevels;
import gregtech.registry.GTMiscBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Two ends in two dimensions, and what goes from one to the other. */
@ExtendWith(EphemeralTestServerProvider.class)
class MiniPortalTest {
    private static final BlockPos HERE = new BlockPos(72, 200, 72);
    /** Nine blocks there are 72 here. */
    private static final BlockPos THERE = new BlockPos(9, 100, 9);

    @Test
    void distancesCountInTheOverworld() {
        PortalKind nether = PortalKind.NETHER;
        assertEquals(0, nether.distance(Level.OVERWORLD, HERE, Level.NETHER, THERE));
        assertEquals(64, nether.distance(Level.NETHER, THERE, Level.OVERWORLD, HERE.east(8)));
        assertEquals(-1, nether.distance(Level.OVERWORLD, HERE.east(128), Level.NETHER, THERE));
        assertEquals(-1, nether.distance(Level.OVERWORLD, HERE, Level.OVERWORLD, HERE.above()));
        assertEquals(-1, nether.distance(Level.OVERWORLD, HERE, Level.END, THERE));
        assertEquals(0, PortalKind.END.distance(Level.OVERWORLD, new BlockPos(256, 0, 0), Level.END, new BlockPos(2, 0, 0)));
    }

    @Test
    void itemsAndSignalsReachTheOtherEnd(MinecraftServer server) {
        server.submit(() -> {
            ServerLevel here = TestLevels.overworld(server);
            ServerLevel there = server.getLevel(Level.NETHER);
            here.getChunkAt(HERE);
            there.getChunkAt(THERE);
            try {
                MiniPortalBlockEntity near = place(here, HERE);
                MiniPortalBlockEntity far = place(there, THERE);
                there.setBlockAndUpdate(THERE.east(), Blocks.CHEST.defaultBlockState());
                assertNull(here.getCapability(Capabilities.ItemHandler.BLOCK, HERE, Direction.WEST), "Closed");
                near.setOpen(true);
                assertNull(near.target());
                far.setOpen(true);
                assertSame(far, near.target());
                assertSame(near, far.target());

                // In on the west side here, out on the east side there.
                IItemHandler items = here.getCapability(Capabilities.ItemHandler.BLOCK, HERE, Direction.WEST);
                assertEquals(27, items.getSlots());
                assertTrue(items.insertItem(0, new ItemStack(Items.DIAMOND, 5), true).isEmpty());
                Container chest = (Container) there.getBlockEntity(THERE.east());
                assertTrue(chest.isEmpty(), "Only simulated");
                assertTrue(items.insertItem(0, new ItemStack(Items.DIAMOND, 5), false).isEmpty());
                assertEquals(5, chest.getItem(0).getCount());
                assertEquals(2, items.extractItem(0, 2, false).getCount());
                assertEquals(3, chest.getItem(0).getCount());
                assertEquals(0, here.getCapability(Capabilities.ItemHandler.BLOCK, HERE, Direction.EAST).getSlots());

                here.setBlockAndUpdate(HERE.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                near.tick();
                far.tick();
                assertEquals(15, far.signalAt(Direction.SOUTH));
                assertEquals(0, far.signalAt(Direction.WEST));

                far.setOpen(false);
                assertNull(near.target());
                assertEquals(0, items.getSlots());
                assertFalse(far.isOpen());
                assertEquals(3, chest.getItem(0).getCount());
            } finally {
                for (BlockPos pos : new BlockPos[] {HERE, HERE.north()}) here.removeBlock(pos, false);
                for (BlockPos pos : new BlockPos[] {THERE.east(), THERE}) there.removeBlock(pos, false);
            }
        }).join();
    }

    private static MiniPortalBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, GTMiscBlocks.miniPortals().get(PortalKind.NETHER).get().defaultBlockState());
        return (MiniPortalBlockEntity) level.getBlockEntity(pos);
    }
}
