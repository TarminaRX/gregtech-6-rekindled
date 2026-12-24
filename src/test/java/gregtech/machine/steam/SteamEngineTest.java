package gregtech.machine.steam;

import gregtech.TestPlayers;
import gregtech.machine.TestSite;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSteamMachines;
import gregtech.registry.GTTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SteamEngineTest {
    @Test
    void everyEngineHasTheExportedValues(MinecraftServer server) {
        assertEquals(28, GTSteamMachines.engines().size());
        GTSteamMachines.engines().forEach(engine -> {
            EngineProcess process = engine.get().createProcess();
            assertTrue(process.output() > 0 && process.capacity() > 0 && process.efficiency() > 0, engine.getId().toString());
            assertEquals("ENERGY.KINETIC_PUSH", engine.get().definition().parameters().getString("gt.energy.emitted"));
        });
    }

    @Test
    void takesSteamOnlyFromBehind(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            for (Direction side : Direction.values()) {
                assertEquals(side == Direction.WEST ? 50 : 0, fill(site, side, "steam", 50), side.getName());
                assertEquals(0, fill(site, side, "water", 50));
            }
            assertEquals(50, engine.process().steam());
            assertEquals(4_750, fill(site, Direction.WEST, "steam", 10_000));
        });
    }

    /** The first of the four sides that has room gets the water, starting at the bottom. */
    @Test
    void usedSteamBecomesDistilledWater(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            var above = site.place(site.center().above(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            var north = site.place(site.center().north(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            var front = site.place(site.center().east(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            fill(site, Direction.WEST, "steam", 1_100);
            site.tick(1, engine);
            assertEquals(100, engine.process().steam());
            assertEquals(5 * 50, engine.process().energy());
            assertEquals(5, above.water().getAmount());
            assertTrue(above.water().is(GTFluids.get("ic2distilledwater")));
            assertTrue(north.water().isEmpty());
            assertTrue(front.water().isEmpty());
        });
    }

    @Test
    void itsStrokesBlowAirIntoACrucible(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            CrucibleBlockEntity crucible = site.place(site.center().east(), "crucible/ceramic", CrucibleBlockEntity.class);
            engine.process().load(0, 12_000, 15, 0, true, false);
            site.tick(1, engine);
            assertEquals(12_000 - 12, engine.process().energy());
            assertTrue(crucible.process().contents().materials().stream().anyMatch(material -> material.name().equals("Air")));
        });
    }

    @Test
    void wrenchesTurnItInAllSixDirections(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            engine.process().load(0, 100, 0, 0, false, false);
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.WRENCH.get().create(ToolMaterials.of("Steel", "Steel")));
            for (Direction side : Direction.values()) {
                assertEquals(InteractionResult.SUCCESS, player.getMainHandItem().onItemUseFirst(
                        new UseOnContext(player, InteractionHand.MAIN_HAND, hit(site.center(), side))));
                assertEquals(side, engine.getBlockState().getValue(SteamEngineBlock.FACING));
            }
            assertEquals(engine, site.level.getBlockEntity(site.center()));
            assertEquals(100, engine.process().energy());
        });
    }

    @Test
    void aSoftHammerRestartsItAfterOverheating(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            engine.process().load(0, 0, 0, 0, false, true);
            assertEquals(0, fill(site, Direction.WEST, "steam", 50));
            ServerPlayer player = TestPlayers.holding(site.level, GTTools.SOFT_HAMMER.get().create(ToolMaterials.of("Rubber", "Wood")));
            player.getMainHandItem().onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(site.center(), Direction.UP)));
            assertFalse(engine.process().isStopped());
            assertEquals(50, fill(site, Direction.WEST, "steam", 50));
        });
    }

    @Test
    void facesWhoeverPlacesIt(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlock block = GTSteamMachines.engines().getFirst().get();
            ServerPlayer player = TestPlayers.holding(site.level, block.asItem().getDefaultInstance());
            player.setYRot(0); // Looks to the south.
            assertEquals(Direction.NORTH, placedFacing(block, player, site.center(), 0));
            assertEquals(Direction.UP, placedFacing(block, player, site.center(), 70));
            assertEquals(Direction.DOWN, placedFacing(block, player, site.center(), -70));
        });
    }

    @Test
    void savesEverythingAndTellsClientsItsTemperature(MinecraftServer server) {
        TestSite.on(server, site -> {
            SteamEngineBlockEntity engine = engine(site, Direction.EAST);
            engine.process().load(300, 5_000, 7, 2, true, true);
            CompoundTag saved = engine.saveWithoutMetadata(server.registryAccess());
            SteamEngineBlockEntity loaded = engine(site, Direction.EAST);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(300, loaded.process().steam());
            assertEquals(5_000, loaded.process().energy());
            assertEquals(7, loaded.process().temperature());
            assertEquals(2, loaded.process().stroke());
            assertTrue(loaded.process().isActive());
            assertTrue(loaded.process().isStopped());

            SteamEngineBlockEntity onClient = engine(site, Direction.EAST);
            onClient.handleUpdateTag(loaded.getUpdateTag(server.registryAccess()), server.registryAccess());
            assertEquals(7, onClient.displayedTemperature());
        });
    }

    private static SteamEngineBlockEntity engine(TestSite site, Direction facing) {
        site.level.removeBlock(site.center(), false);
        SteamEngineBlockEntity engine = site.place(site.center(), "engine/steam/bronze", SteamEngineBlockEntity.class);
        site.level.setBlockAndUpdate(site.center(), engine.getBlockState().setValue(SteamEngineBlock.FACING, facing));
        return engine;
    }

    private static int fill(TestSite site, Direction side, String fluid, int amount) {
        IFluidHandler tank = site.level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
        return tank.fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE);
    }

    private static Direction placedFacing(SteamEngineBlock block, ServerPlayer player, BlockPos pos, float pitch) {
        player.setXRot(pitch);
        return block.getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                hit(pos, Direction.UP))).getValue(SteamEngineBlock.FACING);
    }

    private static BlockHitResult hit(BlockPos pos, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(pos), side, pos, false);
    }
}
