package gregtech.block.building;

import gregtech.TestPlayers;
import gregtech.cover.CoverHosts;
import gregtech.cover.Covers;
import gregtech.machine.TestSite;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTBuildingBlocks.Track;
import gregtech.registry.GTBuildingBlocks.TrackKind;
import gregtech.registry.GTScaffolds;
import gregtech.registry.GTTools;
import gregtech.registry.GTWoods;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What one climbs and drives on. */
@ExtendWith(EphemeralTestServerProvider.class)
class ScaffoldsAndRailsTest {
    private static ScaffoldBlock scaffold() {
        return GTScaffolds.scaffolds().getFirst().get();
    }

    private static ItemStack steel(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    /** Lets everything planned in the site happen, until nothing changes any more. */
    private static void settle(TestSite site) {
        for (int round = 0; round < 12; round++) {
            for (BlockPos pos : BlockPos.betweenClosed(site.center().offset(-5, -5, -5), site.center().offset(5, 5, 5))) {
                BlockState state = site.level.getBlockState(pos);
                if (state.getBlock() instanceof ScaffoldBlock || state.getBlock() instanceof RopeBlock) state.tick(site.level, pos.immutable(), site.level.random);
            }
        }
    }

    private static int design(TestSite site, BlockPos pos) {
        BlockState state = site.level.getBlockState(pos);
        return state.getBlock() instanceof ScaffoldBlock ? state.getValue(ScaffoldBlock.DESIGN) : -1;
    }

    // Scaffolds

    @Test
    void thereAreAllScaffoldsAndRopes(MinecraftServer server) {
        assertEquals(60, GTScaffolds.scaffolds().size());
        assertEquals(6, GTScaffolds.ropes().size());
    }

    @Test
    void towersHaveAHatchOnTop(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos ground = site.center().below();
            site.level.setBlockAndUpdate(ground, Blocks.STONE.defaultBlockState());
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(scaffold(), 9));
            player.setPos(Vec3.atBottomCenterOf(site.center()));
            BuildingBlocksTest.click(player, ground, Direction.UP);
            assertEquals(ScaffoldBlock.CLOSED, design(site, site.center()), "The player does not stand in the way");
            BuildingBlocksTest.click(player, site.center(), Direction.UP);
            BuildingBlocksTest.click(player, site.center().above(), Direction.UP);
            settle(site);
            assertEquals(List.of(ScaffoldBlock.MIDDLE, ScaffoldBlock.MIDDLE, ScaffoldBlock.TOP),
                    List.of(design(site, site.center()), design(site, site.center().above()), design(site, site.center().above(2))));
            assertEquals(6, player.getMainHandItem().getCount());

            BlockState top = site.level.getBlockState(site.center().above(2));
            BlockPos topPos = site.center().above(2);
            player.setPos(Vec3.atBottomCenterOf(topPos.above()));
            assertTrue(isClosedAbove(site, top, topPos, player));
            player.setShiftKeyDown(true);
            assertFalse(isClosedAbove(site, top, topPos, player), "Sneaking opens the hatch");
            player.setShiftKeyDown(false);
            player.setPos(Vec3.atBottomCenterOf(topPos));
            assertFalse(isClosedAbove(site, top, topPos, player), "It opens from below");
            assertTrue(top.isLadder(site.level, topPos, player));
        });
    }

    private static boolean isClosedAbove(TestSite site, BlockState state, BlockPos pos, ServerPlayer player) {
        return state.getCollisionShape(site.level, pos, CollisionContext.of(player)).toAabbs().stream().anyMatch(box -> box.contains(0.5, 0.95, 0.5));
    }

    @Test
    void bridgesFallWhenTheirTowerDoes(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            BlockState alongX = scaffold().defaultBlockState().setValue(ScaffoldBlock.FACING, Direction.EAST);
            for (int x = 0; x < 4; x++) site.level.setBlockAndUpdate(site.center().east(x), alongX);
            settle(site);
            for (int x = 1; x < 4; x++) assertEquals(ScaffoldBlock.BRIDGE, design(site, site.center().east(x)));

            // One that looks the other way has nothing to hold on to.
            List<ItemEntity> fallen = site.itemsDroppedBy(() -> {
                site.level.setBlockAndUpdate(site.center().south(), alongX.setValue(ScaffoldBlock.FACING, Direction.WEST));
                settle(site);
            });
            assertEquals(1, fallen.size());

            fallen = site.itemsDroppedBy(() -> {
                site.level.removeBlock(site.center(), false);
                settle(site);
            });
            assertEquals(3, fallen.stream().mapToInt(item -> item.getItem().getCount()).sum(), "Nothing is lost or doubled");
            for (int x = 1; x < 4; x++) assertTrue(site.level.isEmptyBlock(site.center().east(x)));
        });
    }

    @Test
    void onlyClosedScaffoldsTakeCovers(MinecraftServer server) {
        ScaffoldBlock scaffold = scaffold();
        assertTrue(CoverHosts.isHost(scaffold));
        for (int design = 0; design < 4; design++) {
            assertEquals(design == ScaffoldBlock.CLOSED, scaffold.allowsCover(scaffold.defaultBlockState().setValue(ScaffoldBlock.DESIGN, design), Direction.NORTH));
        }
    }

    @Test
    void coversFallOffWhenAScaffoldOpens(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center().below(), Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center(), scaffold().defaultBlockState().setValue(ScaffoldBlock.DESIGN, ScaffoldBlock.CLOSED));
            ItemStack panel = GTWoods.panels().values().iterator().next().item().toStack();
            assertTrue(Covers.install(site.level.getBlockEntity(site.center()), Direction.NORTH, panel.copy()));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> {
                site.level.setBlockAndUpdate(site.center().above(), scaffold().defaultBlockState());
                settle(site);
                settle(site);
            });
            assertEquals(1, dropped.size());
            assertTrue(ItemStack.matches(panel, dropped.getFirst().getItem()));
        });
    }

    // Ropes

    @Test
    void ropesGetLongerAndComeDownAsAWhole(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos ceiling = site.center().above(3);
            site.level.setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
            RopeBlock rope = GTScaffolds.ropes().get(32_012).get();
            ServerPlayer player = TestPlayers.holding(site.level, new ItemStack(rope, 5));
            player.setPos(Vec3.atBottomCenterOf(site.center()));
            for (int i = 0; i < 4; i++) BuildingBlocksTest.click(player, i == 0 ? ceiling : ceiling.below(), i == 0 ? Direction.DOWN : Direction.NORTH);
            settle(site);
            for (int i = 1; i <= 4; i++) {
                assertEquals(rope.defaultBlockState().setValue(RopeBlock.FACING, Direction.UP), site.level.getBlockState(ceiling.below(i)));
            }
            assertEquals(1, player.getMainHandItem().getCount());
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> player.gameMode.destroyBlock(ceiling.below()));
            assertEquals(4, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
            for (int i = 1; i <= 4; i++) assertTrue(site.level.isEmptyBlock(ceiling.below(i)));
        });
    }

    @Test
    void ropesFallWithoutAnythingToHangOn(MinecraftServer server) {
        TestSite.on(server, site -> {
            RopeBlock rope = GTScaffolds.ropes().get(32_112).get();
            BlockState onWall = rope.defaultBlockState().setValue(RopeBlock.FACING, Direction.EAST);
            site.level.setBlockAndUpdate(site.center().east(), Blocks.STONE.defaultBlockState());
            site.level.setBlockAndUpdate(site.center(), onWall);
            site.level.setBlockAndUpdate(site.center().below(), onWall);
            settle(site);
            assertEquals(onWall, site.level.getBlockState(site.center().below()));
            List<ItemEntity> dropped = site.itemsDroppedBy(() -> {
                site.level.removeBlock(site.center().east(), false);
                settle(site);
            });
            assertEquals(2, dropped.size());
        });
    }

    // Rails

    private static Track track(TrackKind kind, String material) {
        return GTBuildingBlocks.tracks().stream().filter(track -> track.kind() == kind && track.material().name().equals(material)).findFirst().orElseThrow();
    }

    /** Three in a row from north to south. */
    private static void lay(TestSite site, BlockState rail) {
        for (int z = -1; z <= 1; z++) site.level.setBlockAndUpdate(site.center().offset(0, -1, z), Blocks.STONE.defaultBlockState());
        for (int z = -1; z <= 1; z++) site.level.setBlockAndUpdate(site.center().offset(0, 0, z), rail);
    }

    private static Minecart cart(TestSite site, double speed) {
        Minecart cart = new Minecart(site.level, site.center().getX() + 0.5, site.center().getY(), site.center().getZ() + 0.5);
        cart.setDeltaMovement(0, 0, speed);
        return cart;
    }

    @Test
    void railsAreOnlyFastBetweenOthersOnAStraightLine(MinecraftServer server) {
        TestSite.on(server, site -> {
            BaseRailBlock rail = (BaseRailBlock) track(TrackKind.PLAIN, "adamantium").block().get();
            lay(site, rail.defaultBlockState());
            BlockState state = site.level.getBlockState(site.center());
            float fast = rail.getRailMaxSpeed(state, site.level, site.center(), cart(site, 0));
            assertTrue(fast == 4 || fast == 1, "Slower only near unloaded chunks, but was " + fast);
            assertEquals(0.4F, rail.getRailMaxSpeed(state, site.level, site.center().south(), cart(site, 0)));
            BaseRailBlock slow = (BaseRailBlock) track(TrackKind.PLAIN, "aluminium").block().get();
            assertEquals(0.2F, slow.getRailMaxSpeed(slow.defaultBlockState(), site.level, site.center(), cart(site, 0)));
        });
    }

    @Test
    void railsStayWithoutGroundButStripesDoNot(MinecraftServer server) {
        TestSite.on(server, site -> {
            for (Track track : GTBuildingBlocks.tracks()) {
                lay(site, track.block().get().defaultBlockState());
                site.level.removeBlock(site.center().below(), false);
                assertTrue(site.level.getBlockState(site.center()).is(track.block().get()), track.toString());
            }
            lay(site, GTBuildingBlocks.ROAD_STRIPE.get().defaultBlockState());
            site.level.removeBlock(site.center().below(), false);
            assertTrue(site.level.isEmptyBlock(site.center()));
        });
    }

    @Test
    void boostersDoubleOrHalveTheSpeed(MinecraftServer server) {
        TestSite.on(server, site -> {
            BoosterTrackBlock booster = (BoosterTrackBlock) track(TrackKind.BOOSTER, "steel").block().get();
            lay(site, booster.defaultBlockState());
            BlockState off = site.level.getBlockState(site.center());
            Minecart cart = cart(site, 0.2);
            booster.onMinecartPass(off, site.level, site.center(), cart);
            assertEquals(0.1, cart.getDeltaMovement().z, 1e-6);
            cart.setDeltaMovement(0, 0, 0.02);
            booster.onMinecartPass(off, site.level, site.center(), cart);
            assertEquals(Vec3.ZERO, cart.getDeltaMovement());

            // Power goes on along the line.
            site.level.setBlockAndUpdate(site.center().north().east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            for (int z = -1; z <= 1; z++) assertTrue(site.level.getBlockState(site.center().south(z)).getValue(BoosterTrackBlock.POWERED), "Rail " + z);
            BlockState on = site.level.getBlockState(site.center());
            cart.setDeltaMovement(0, 0, 0.2);
            booster.onMinecartPass(on, site.level, site.center(), cart);
            assertEquals(0.4, cart.getDeltaMovement().z, 1e-6);

            // From a wall it starts by itself.
            site.level.setBlockAndUpdate(site.center().south(), Blocks.STONE.defaultBlockState());
            cart.setDeltaMovement(Vec3.ZERO);
            booster.onMinecartPass(on, site.level, site.center(), cart);
            assertEquals(-0.02, cart.getDeltaMovement().z, 1e-6);
        });
    }

    @Test
    void softHammersSwitchBoostersAndBladesSwitchReflectors(MinecraftServer server) {
        TestSite.on(server, site -> {
            lay(site, track(TrackKind.BOOSTER, "bronze").block().get().defaultBlockState());
            BuildingBlocksTest.click(TestPlayers.holding(site.level, steel(GTTools.SOFT_HAMMER.get())), site.center(), Direction.UP);
            assertTrue(site.level.getBlockState(site.center()).getValue(BoosterTrackBlock.POWERED));

            site.level.setBlockAndUpdate(site.center(), GTBuildingBlocks.ROAD_STRIPE.get().defaultBlockState());
            boolean hasReflector = false;
            for (MaterialToolItem tool : List.of(GTTools.CROWBAR.get(), GTTools.CHISEL.get(), GTTools.KNIFE.get(), GTTools.SCISSORS.get())) {
                BuildingBlocksTest.click(TestPlayers.holding(site.level, steel(tool)), site.center(), Direction.UP);
                BlockState state = site.level.getBlockState(site.center());
                hasReflector = !hasReflector;
                assertEquals(hasReflector, state.getValue(RoadStripeBlock.REFLECTOR), tool.toString());
                assertEquals(RailShape.NORTH_SOUTH, state.getValue(RoadStripeBlock.SHAPE), "It is not turned");
            }
        });
    }
}
