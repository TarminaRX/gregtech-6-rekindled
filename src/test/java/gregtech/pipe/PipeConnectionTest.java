package gregtech.pipe;

import gregtech.TestPlayers;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class PipeConnectionTest {
    @Test
    void placingAgainstAPipeConnectsBoth(MinecraftServer server) {
        PipeSite.on(server, site -> {
            site.place(site.center(), "medium/bronze");
            assertTrue(site.use(PipeSite.item("medium/bronze"), site.center(), Direction.EAST, PipeSite.MIDDLE).consumesAction());
            BlockPos placed = site.center().east();
            assertTrue(site.isConnected(placed, Direction.WEST));
            assertTrue(site.isConnected(site.center(), Direction.EAST));
            assertFalse(site.isConnected(placed, Direction.EAST));
        });
    }

    /** Stone has no tank, so nothing happens there. An open end that points here is taken up as well. */
    @Test
    void placingTakesUpOpenEnds(MinecraftServer server) {
        PipeSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            site.place(site.center().north(), "small/copper", Direction.SOUTH);
            site.place(site.center().west(), "small/copper", Direction.NORTH);
            site.use(PipeSite.item("small/copper"), site.center().below(), Direction.UP, new Vec3(0.5, 1, 0.5));
            assertFalse(site.isConnected(site.center(), Direction.DOWN));
            assertTrue(site.isConnected(site.center(), Direction.NORTH));
            assertFalse(site.isConnected(site.center(), Direction.WEST));
        });
    }

    @Test
    void wrenchOpensAndClosesTheSideItPointsAt(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity pipe = site.place(site.center(), "medium/bronze");
            site.place(site.center().east(), "large/steel");
            Vec3 eastEdge = new Vec3(0.9, 0.5, 0);
            assertEquals(InteractionResult.SUCCESS, site.wrench(site.center(), Direction.NORTH, eastEdge));
            assertTrue(site.isConnected(site.center(), Direction.EAST));
            assertTrue(site.isConnected(site.center().east(), Direction.WEST));
            assertSame(pipe, site.pipe(site.center()));

            assertEquals(InteractionResult.SUCCESS, site.wrench(site.center(), Direction.NORTH, eastEdge));
            assertFalse(site.isConnected(site.center(), Direction.EAST));
            assertFalse(site.isConnected(site.center().east(), Direction.WEST));

            // Into thin air and into liquids it opens an end, but not into a solid block.
            assertEquals(InteractionResult.SUCCESS, site.wrench(site.center(), Direction.NORTH, new Vec3(0.5, 0.5, 0)));
            assertTrue(site.isConnected(site.center(), Direction.NORTH));
            site.site().level.setBlockAndUpdate(site.center().above(), Blocks.STONE.defaultBlockState());
            site.wrench(site.center(), Direction.UP, new Vec3(0.5, 1, 0.5));
            assertFalse(site.isConnected(site.center(), Direction.UP));
        });
    }

    @Test
    void endsStayOpenWhenANeighbourIsGone(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(3, "medium/bronze");
            site.site().level.removeBlock(row[1].getBlockPos(), false);
            assertTrue(site.isConnected(row[0].getBlockPos(), Direction.EAST));
            assertTrue(site.isConnected(row[2].getBlockPos(), Direction.WEST));
        });
    }

    /** Only a pipe that holds at least a third of a cauldron. Lava is not something that pipes pour there. */
    @Test
    void connectsToCauldrons(MinecraftServer server) {
        PipeSite.on(server, site -> {
            Map.of("small/wood", false, "large/wood", true).forEach((pipe, expected) -> {
                site.site().level.setBlockAndUpdate(site.center().below(), Blocks.CAULDRON.defaultBlockState());
                site.place(site.center(), pipe);
                site.wrench(site.center(), Direction.DOWN, new Vec3(0.5, 0, 0.5));
                assertEquals(expected, site.isConnected(site.center(), Direction.DOWN), pipe);
            });
            site.site().level.setBlockAndUpdate(site.center().below(), Blocks.LAVA_CAULDRON.defaultBlockState());
            site.place(site.center(), "large/steel");
            site.wrench(site.center(), Direction.DOWN, new Vec3(0.5, 0, 0.5));
            assertFalse(site.isConnected(site.center(), Direction.DOWN));
        });
    }

    /** Diameters are 4 and 12 sixteenths. The arm of the large pipe is only as wide as the tiny one it leads to. */
    @Test
    void shapesFollowTheConnections(MinecraftServer server) {
        PipeSite.on(server, site -> {
            var level = site.site().level;
            site.place(site.center(), "large/invar", Direction.EAST, Direction.UP);
            site.place(site.center().east(), "tiny/invar", Direction.WEST);
            BlockPos pos = site.center();
            assertEquals(new AABB(2 / 16.0, 2 / 16.0, 2 / 16.0, 1, 1, 14 / 16.0), site.state(pos).getShape(level, pos).bounds());
            var collision = site.state(pos).getCollisionShape(level, pos);
            assertTrue(collision.toAabbs().stream().anyMatch(box -> box.maxX == 1 && box.minY == 6 / 16.0 && box.maxY == 10 / 16.0));
            assertTrue(collision.toAabbs().stream().anyMatch(box -> box.maxY == 1 && box.minX == 2 / 16.0));

            // Steel hurts whoever touches it, so its arms leave room to get into the block.
            site.place(pos, "medium/steel", Direction.EAST);
            assertEquals(14 / 16.0, site.state(pos).getCollisionShape(level, pos).max(Direction.Axis.X));
            site.place(pos, "huge/steel");
            assertEquals(new AABB(2 / 16.0, 2 / 16.0, 2 / 16.0, 14 / 16.0, 14 / 16.0, 14 / 16.0),
                    site.state(pos).getCollisionShape(level, pos).bounds());
            assertTrue(site.state(pos).isFaceSturdy(level, pos, Direction.UP));
            assertTrue(site.state(pos).isSolidRender(level, pos));
        });
    }

    @Test
    void whoHoldsAWrenchCanReachEverySide(MinecraftServer server) {
        PipeSite.on(server, site -> {
            site.place(site.center(), "tiny/steel");
            var level = site.site().level;
            var holder = TestPlayers.holding(level, GTTools.WRENCH.get()
                    .create(ToolMaterials.of("Steel", "Steel")));
            var state = site.state(site.center());
            assertEquals(1, state.getShape(level, site.center(), CollisionContext.of(holder)).bounds().getXsize());
            assertEquals(0.25, state.getShape(level, site.center()).bounds().getXsize());
        });
    }

    @Test
    void connectionsTurnWithStructures(MinecraftServer server) {
        PipeSite.on(server, site -> {
            site.place(site.center(), "tiny/steel", Direction.NORTH, Direction.UP);
            var turned = site.state(site.center()).rotate(Rotation.CLOCKWISE_90);
            assertTrue(ConnectorBlock.isConnected(turned, Direction.EAST));
            assertTrue(ConnectorBlock.isConnected(turned, Direction.UP));
            assertFalse(ConnectorBlock.isConnected(turned, Direction.NORTH));
        });
    }
}
