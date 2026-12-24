package gregtech.machine.rotation;

import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.registry.GTFluids;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class SteamTurbineTest {
    /** All of them turn two thirds of the energy in the steam into rotation. */
    @Test
    void everyTurbineHasTheExportedValues(MinecraftServer server) {
        assertEquals(15, GTRotation.steamTurbines().size());
        GTRotation.steamTurbines().forEach(turbine -> {
            var parameters = turbine.get().definition().parameters();
            assertEquals("ENERGY.STEAM", parameters.getString("gt.energy.accepted"));
            assertEquals("ENERGY.KINETIC_ROTATION", parameters.getString("gt.energy.emitted"));
            SteamTurbineProcess process = turbine.get().createProcess();
            assertEquals(process.output().recommended() * 3, process.input().recommended());
        });
    }

    @Test
    void takesSteamOnlyFromBehind(MinecraftServer server) {
        RotationSite.on(server, site -> {
            turbine(site, Direction.EAST);
            for (Direction side : Direction.values()) {
                assertEquals(side == Direction.WEST ? 48 : 0, fill(site, side, "steam", 48), side.getName());
                assertEquals(0, fill(site, side, "water", 48));
            }
            // A pipe has nothing to connect to in front.
            assertNull(tank(site, Direction.EAST));
            assertEquals(4 * 96 - 48, fill(site, Direction.WEST, "steam", 10_000));
        });
    }

    @Test
    void turnsAnAxleAndGivesBackWater(MinecraftServer server) {
        RotationSite.on(server, site -> {
            SteamTurbineBlockEntity turbine = turbine(site, Direction.EAST);
            AxleBlockEntity axle = site.row(site.center().east(), Direction.EAST, 1, "small/bronze")[0];
            var above = site.site().place(site.center().above(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            for (int tick = 0; tick < 100; tick++) {
                fill(site, Direction.WEST, "steam", 48);
                site.site().tick(1, turbine, axle);
            }
            assertEquals(TurbineMotion.CLOCKWISE_SLOW, motion(site));
            // It is turned from its western end, where it seems to turn the other way.
            assertEquals(AxleRotation.COUNTERCLOCKWISE, site.rotationAt(axle.getBlockPos()));
            assertEquals(100 * 48 / 200, above.water().getAmount(), 1);
            assertTrue(above.water().is(GTFluids.get("ic2distilledwater")));

            assertTrue(site.inspect(site.center()).matches("Clockwise|.*\\.clockwise"));
            assertEquals(InteractionResult.SUCCESS, site.monkeyWrench(site.center(), Direction.NORTH));
            assertTrue(site.inspect(site.center()).matches("Counterclockwise|.*\\.counterclockwise"));
            for (int tick = 0; tick < 5; tick++) {
                fill(site, Direction.WEST, "steam", 96);
                site.site().tick(1, turbine, axle);
            }
            assertEquals(AxleRotation.CLOCKWISE, site.rotationAt(axle.getBlockPos()));
            assertEquals(TurbineMotion.COUNTERCLOCKWISE_FAST, motion(site));

            // It is shown as running for a while after it has stopped.
            site.site().tick(60, turbine, axle);
            assertTrue(motion(site) != TurbineMotion.STILL);
            site.site().tick(10, turbine, axle);
            assertEquals(TurbineMotion.STILL, motion(site));
            assertEquals(AxleRotation.NONE, site.rotationAt(axle.getBlockPos()));
        });
    }

    @Test
    void whoeverStandsOnTheRotorIsTurned(MinecraftServer server) {
        RotationSite.on(server, site -> {
            turbine(site, Direction.UP);
            ServerPlayer player = site.player(ItemStack.EMPTY);
            for (TurbineMotion motion : TurbineMotion.values()) {
                player.setYRot(0);
                var state = site.site().level.getBlockState(site.center()).setValue(SteamTurbineBlock.MOTION, motion);
                state.getBlock().stepOn(site.site().level, site.center(), state, player);
                float expected = switch (motion) {
                    case STILL -> 0;
                    case CLOCKWISE_SLOW -> 5;
                    case CLOCKWISE_FAST -> 10;
                    case COUNTERCLOCKWISE_SLOW -> -5;
                    case COUNTERCLOCKWISE_FAST -> -10;
                };
                assertEquals(expected, player.getYRot());
            }
        });
    }

    @Test
    void facesWhoeverPlacesItAndCanBeTurned(MinecraftServer server) {
        RotationSite.on(server, site -> {
            ServerPlayer player = site.player(GTRotation.steamTurbines().getFirst().toStack());
            player.setYRot(0);
            var click = new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false);
            for (var expected : new Object[][] {{0F, Direction.NORTH}, {70F, Direction.UP}, {-70F, Direction.DOWN}}) {
                player.setXRot((float) expected[0]);
                assertEquals(expected[1], GTRotation.steamTurbines().getFirst().get().getStateForPlacement(
                        new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), click)).getValue(ConverterBlock.FACING));
            }
            turbine(site, Direction.EAST);
            for (Direction side : Direction.values()) {
                assertEquals(InteractionResult.SUCCESS, site.wrench(site.center(), side));
                assertEquals(side, site.site().level.getBlockState(site.center()).getValue(ConverterBlock.FACING));
            }
        });
    }

    @Test
    void savesEverything(MinecraftServer server) {
        RotationSite.on(server, site -> {
            SteamTurbineBlockEntity turbine = turbine(site, Direction.EAST);
            turbine.process().load(10, 20, 30, 40, true);
            CompoundTag saved = turbine.saveWithoutMetadata(server.registryAccess());
            SteamTurbineBlockEntity loaded = turbine(site, Direction.EAST);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(10, loaded.process().energy());
            assertEquals(20, loaded.process().steam());
            assertEquals(30, loaded.process().usedSteam());
            assertEquals(40, loaded.process().energyNextTick());
            assertTrue(loaded.process().isCounterclockwise());
        });
    }

    private static TurbineMotion motion(RotationSite site) {
        return site.site().level.getBlockState(site.center()).getValue(SteamTurbineBlock.MOTION);
    }

    private static SteamTurbineBlockEntity turbine(RotationSite site, Direction facing) {
        BlockPos pos = site.center();
        site.site().level.removeBlock(pos, false);
        return site.machine(pos, "turbine/steam/bronze", facing, SteamTurbineBlockEntity.class);
    }

    private static IFluidHandler tank(RotationSite site, Direction side) {
        return site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), side);
    }

    private static int fill(RotationSite site, Direction side, String fluid, int amount) {
        IFluidHandler tank = tank(site, side);
        return tank == null ? 0 : tank.fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE);
    }
}
