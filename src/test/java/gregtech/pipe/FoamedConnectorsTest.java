package gregtech.pipe;

import gregtech.GregTech;
import gregtech.TestPlayers;
import gregtech.block.building.FoamCanItem;
import gregtech.cover.Covers;
import gregtech.machine.TestSite;
import gregtech.registry.GTBuildingBlocks;
import gregtech.registry.GTTools;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.wire.redstone.BareRedstoneWireBlock;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Foam around pipes, wires and axles. */
@ExtendWith(EphemeralTestServerProvider.class)
class FoamedConnectorsTest {
    /** Numbers of cans in the original: lime foam, black foam with an owner, the remover and the hardener. */
    private static final int LIME = 1120;
    private static final int OWNED = 1132;
    private static final int REMOVER = 1196;
    private static final int HARDENER = 1198;

    /** One of every class. */
    private static List<ConnectorBlock> thinOnes() {
        return List.copyOf(BuiltInRegistries.BLOCK.stream().filter(ConnectorBlock.class::isInstance).map(ConnectorBlock.class::cast)
                .filter(block -> block.diameter() < ConnectorBlock.BLOCK_WIDTH)
                .collect(Collectors.toMap(Object::getClass, block -> block, (first, second) -> first)).values());
    }

    private static ConnectorBlock block(String path) {
        return (ConnectorBlock) BuiltInRegistries.BLOCK.getOptional(GregTech.id(path)).orElseThrow();
    }

    private static ConnectorBlock pipe() {
        return block("fluid_pipe/medium/bronze");
    }

    private static ItemStack can(int number) {
        return GTBuildingBlocks.cans().get(number).toStack();
    }

    private static ItemStack steel(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Wood"));
    }

    private static ServerPlayer click(TestSite site, ServerPlayer player, ItemStack held, BlockPos pos, Direction side) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, site.level, held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false));
        return player;
    }

    private static ServerPlayer player(TestSite site) {
        return TestPlayers.holding(site.level, ItemStack.EMPTY);
    }

    private static ConnectorFoam foam(TestSite site) {
        return ConnectorFoam.at(site.level, site.center());
    }

    @Test
    void everyThinConnectorTakesFoamAndBecomesABlock(MinecraftServer server) {
        assertEquals(8, thinOnes().size(), thinOnes().toString());
        TestSite.on(server, site -> thinOnes().forEach(connector -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, connector.defaultBlockState());
            BlockState state = site.level.getBlockState(pos);
            float hardness = state.getDestroySpeed(site.level, pos);
            var thin = state.getCollisionShape(site.level, pos);
            int light = state.getLightBlock(site.level, pos);
            assertFalse(Block.isShapeFullBlock(state.getShape(site.level, pos)));

            ServerPlayer player = click(site, player(site), can(LIME), pos, Direction.UP);
            assertEquals(FoamCanItem.CAPACITY - 10, FoamCanItem.left(player.getMainHandItem()), connector.toString());
            assertEquals(new ConnectorFoam(DyeColor.LIME, false, false, Optional.empty()), foam(site));
            assertTrue(Block.isShapeFullBlock(state.getShape(site.level, pos)), "Fresh foam can be clicked");
            assertSame(thin, state.getCollisionShape(site.level, pos), "but one can walk through it");
            assertEquals(light, state.getLightBlock(site.level, pos));
            assertFalse(state.isFaceSturdy(site.level, pos, Direction.UP));
            assertEquals(0, state.getFlammability(site.level, pos, Direction.UP), connector.toString());

            click(site, player, can(HARDENER), pos, Direction.UP);
            assertTrue(foam(site).isDry());
            assertTrue(Block.isShapeFullBlock(state.getCollisionShape(site.level, pos, CollisionContext.empty())));
            assertTrue(state.isFaceSturdy(site.level, pos, Direction.UP));
            assertEquals(hardness, state.getDestroySpeed(site.level, pos));
            assertTrue(state.getExplosionResistance(site.level, pos, null) >= 24);
            // Light is worked out by threads that cannot see block entities.
            int opacity = CompletableFuture.supplyAsync(() -> state.getLightBlock(site.level, pos)).join();
            boolean shines = connector instanceof BareRedstoneWireBlock wire && wire.type().glows();
            assertEquals(shines ? 0 : 15, opacity, connector.toString());
            site.level.removeBlock(pos, false);
            assertNull(foam(site), "It is gone with the block");
        }));
    }

    @Test
    void pipesWithoutRoomTakeNone(MinecraftServer server) {
        TestSite.on(server, site -> {
            ConnectorBlock huge = BuiltInRegistries.BLOCK.stream().filter(ConnectorBlock.class::isInstance).map(ConnectorBlock.class::cast)
                    .filter(block -> block.diameter() == ConnectorBlock.BLOCK_WIDTH).findFirst().orElseThrow();
            site.level.setBlockAndUpdate(site.center(), huge.defaultBlockState());
            ServerPlayer player = click(site, player(site), can(LIME), site.center(), Direction.UP);
            assertEquals(FoamCanItem.CAPACITY, FoamCanItem.left(player.getMainHandItem()));
            assertNull(foam(site));
            assertTrue(site.level.isEmptyBlock(site.center().above()));
        });
    }

    @Test
    void itDriesByItselfAndOnlyDryFoamComesOff(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), pipe().defaultBlockState());
            ServerPlayer player = click(site, player(site), can(LIME), site.center(), Direction.UP);
            click(site, player, can(REMOVER), site.center(), Direction.UP);
            assertNotNull(foam(site), "Fresh foam stays");
            assertEquals(FoamCanItem.CAPACITY, FoamCanItem.left(player.getMainHandItem()));

            int ticks = 0;
            while (!foam(site).isDry() && ticks++ < 200_000) FoamedConnectors.onTick(new LevelTickEvent.Post(() -> true, site.level));
            assertTrue(foam(site).isDry());
            click(site, player, can(REMOVER), site.center(), Direction.UP);
            assertNull(foam(site));
            assertFalse(site.level.getBlockEntity(site.center()).hasData(GTBuildingBlocks.CONNECTOR_FOAM));
            assertFalse(Block.isShapeFullBlock(site.level.getBlockState(site.center()).getShape(site.level, site.center())));
        });
    }

    @Test
    void toolsAndCoversWorkThroughIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            site.level.setBlockAndUpdate(site.center(), pipe().defaultBlockState());
            ServerPlayer player = click(site, player(site), can(LIME), site.center(), Direction.UP);
            click(site, player, can(HARDENER), site.center(), Direction.UP);
            click(site, player, steel(GTTools.WRENCH.get()), site.center(), Direction.EAST);
            assertTrue(ConnectorBlock.isConnected(site.level.getBlockState(site.center()), Direction.EAST));
            assertTrue(foam(site).isDry(), "Changing the block keeps the foam");
            click(site, player, new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("plate/bronze"))), site.center(), Direction.UP);
            assertNotNull(Covers.at(site.level.getBlockEntity(site.center()), Direction.UP));
        });
    }

    @Test
    void contentsFlowAsIfThereWasNone(MinecraftServer server) {
        PipeSite.on(server, site -> {
            FluidPipeBlockEntity[] row = site.row(2, "medium/bronze");
            for (FluidPipeBlockEntity pipe : row) {
                assertTrue(ConnectorFoam.set(pipe.getLevel(), pipe.getBlockPos(), new ConnectorFoam(DyeColor.RED, true, false, Optional.empty())));
            }
            PipeSite.fill(row[0], "steam", 900);
            site.tick(1);
            assertEquals(450, row[1].amountIn(0));
        });
    }

    @Test
    void strangersCannotTouchOwnedFoam(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, pipe().defaultBlockState());
            ServerPlayer owner = click(site, player(site), can(OWNED), pos, Direction.UP);
            ServerPlayer stranger = player(site);
            BlockState state = site.level.getBlockState(pos);
            assertTrue(state.getDestroyProgress(stranger, site.level, pos) > 0, "Not while it is fresh");
            click(site, stranger, can(HARDENER), pos, Direction.UP);
            assertTrue(foam(site).isDry());
            assertEquals(0, state.getDestroyProgress(stranger, site.level, pos));
            assertTrue(state.getDestroyProgress(owner, site.level, pos) > 0);

            click(site, stranger, steel(GTTools.WRENCH.get()), pos, Direction.EAST);
            click(site, stranger, new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("plate/bronze"))), pos, Direction.UP);
            click(site, stranger, can(REMOVER), pos, Direction.UP);
            assertEquals(state, site.level.getBlockState(pos));
            assertNull(Covers.of(site.level.getBlockEntity(pos)));
            assertNotNull(foam(site));

            // Not even from the next pipe.
            click(site, stranger, new ItemStack(pipe()), pos, Direction.EAST);
            BlockState next = site.level.getBlockState(pos.east());
            assertTrue(next.is(pipe()) && !ConnectorBlock.isConnected(next, Direction.WEST));
            click(site, stranger, steel(GTTools.WRENCH.get()), pos.east(), Direction.EAST);
            assertEquals(state, site.level.getBlockState(pos));

            click(site, owner, steel(GTTools.WRENCH.get()), pos, Direction.EAST);
            assertTrue(ConnectorBlock.isConnected(site.level.getBlockState(pos), Direction.EAST));
            click(site, owner, can(REMOVER), pos, Direction.UP);
            assertNull(foam(site));
        });
    }

    @Test
    void theItemKeepsItsFoamButNotTheOwner(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, pipe().defaultBlockState());
            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(pipe()), drop(site)), "Without foam it stacks as before");
            ServerPlayer owner = click(site, player(site), can(OWNED), pos, Direction.UP);
            click(site, owner, can(HARDENER), pos, Direction.UP);
            ItemStack drop = drop(site);
            assertEquals(new ConnectorFoam(DyeColor.BLACK, true, true, Optional.empty()), drop.get(GTBuildingBlocks.FOAM_ON_ITEM));

            site.level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            site.level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            ServerPlayer next = player(site);
            next.setPos(Vec3.atBottomCenterOf(pos.west(3)));
            click(site, next, drop, pos.below(), Direction.UP);
            assertEquals(new ConnectorFoam(DyeColor.BLACK, true, true, Optional.of(next.getUUID())), foam(site));
            assertNull(site.level.getBlockEntity(pos).components().get(GTBuildingBlocks.FOAM_ON_ITEM.get()));
        });
    }

    private static ItemStack drop(TestSite site) {
        List<ItemStack> drops = Block.getDrops(site.level.getBlockState(site.center()), site.level, site.center(),
                site.level.getBlockEntity(site.center()), null, steel(GTTools.WRENCH.get()));
        assertEquals(1, drops.size());
        return drops.getFirst();
    }

    @Test
    void savingAndSendingKeepEverything(MinecraftServer server) {
        TestSite.on(server, site -> {
            BlockPos pos = site.center();
            site.level.setBlockAndUpdate(pos, pipe().defaultBlockState());
            BlockEntity block = site.level.getBlockEntity(pos);
            CompoundTag plain = block.saveWithFullMetadata(site.level.registryAccess());
            for (boolean isOwned : new boolean[] {false, true}) {
                ConnectorFoam foam = new ConnectorFoam(DyeColor.PINK, isOwned, isOwned, isOwned ? Optional.of(UUID.randomUUID()) : Optional.empty());
                ConnectorFoam.set(site.level, pos, foam);
                CompoundTag saved = block.saveWithFullMetadata(site.level.registryAccess());
                assertEquals(foam, ConnectorFoam.of(BlockEntity.loadStatic(pos, block.getBlockState(), saved, site.level.registryAccess())));
                RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), site.level.registryAccess());
                new ConnectorFoam.SyncHandler().write(buffer, foam, true);
                assertEquals(foam, new ConnectorFoam.SyncHandler().read(new FluidPipeBlockEntity(pos, block.getBlockState()), buffer, null));
            }
            ConnectorFoam.set(site.level, pos, null);
            assertEquals(plain, block.saveWithFullMetadata(site.level.registryAccess()), "Nothing is left of it");
        });
    }

    @Test
    void everyLookHasAPicture(MinecraftServer server) {
        for (String look : List.of("construction_foam", "fresh_construction_foam", "owned_construction_foam", "fresh_owned_construction_foam")) {
            assertNotNull(getClass().getResource("/assets/gregtech/textures/block/building/" + look + ".png"), look);
        }
    }
}
