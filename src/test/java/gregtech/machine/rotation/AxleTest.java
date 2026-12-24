package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class AxleTest {
    @Test
    void allAxlesAreThere(MinecraftServer server) {
        assertEquals(52, GTRotation.axles().count());
        // Every size can take twice as many packets as the one before.
        GTRotation.axles().forEach(axle -> {
            AxleType type = axle.get().type();
            if (type.size() == AxleSize.HUGE) return;
            AxleType next = GTRotation.axle(AxleSize.values()[type.size().ordinal() + 1], type.material()).get().type();
            assertEquals(type.maximumPower() * 2, next.maximumPower());
            assertEquals(type.maximumSpeed(), next.maximumSpeed());
        });
    }

    @Test
    void axlesOnlyGoStraight(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos first = site.center();
            site.site().level.setBlockAndUpdate(first.below(), Blocks.STONE.defaultBlockState());
            site.build("axle/medium/bronze", first.below(), Direction.UP);
            assertFalse(site.isConnected(first, Direction.DOWN), "Stone does not turn");
            site.build("axle/medium/bronze", first, Direction.EAST);
            assertTrue(site.isConnected(first, Direction.EAST));
            assertTrue(site.isConnected(first.east(), Direction.WEST));

            // A new one around the corner takes over, and the old one is let go on both sides.
            site.build("axle/small/steel", first, Direction.NORTH);
            assertTrue(site.isConnected(first, Direction.NORTH));
            assertFalse(site.isConnected(first, Direction.EAST));
            assertFalse(site.isConnected(first.east(), Direction.WEST));

            assertEquals(InteractionResult.SUCCESS, site.wrench(first, Direction.SOUTH));
            assertTrue(site.isConnected(first, Direction.SOUTH) && site.isConnected(first, Direction.NORTH));
            site.wrench(first, Direction.SOUTH);
            assertFalse(site.isConnected(first, Direction.SOUTH));
        });
    }

    /** Only where something turns. */
    @Test
    void axlesConnectToWhatTurns(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            site.machine(pos, "turbine/steam/bronze", Direction.EAST, SteamTurbineBlockEntity.class);
            assertConnects(site, pos, Direction.EAST);
            site.machine(pos, "transformer/rotation/bronze", Direction.UP, RotationTransformerBlockEntity.class);
            assertConnects(site, pos, Direction.UP, Direction.DOWN);
            site.machine(pos, "engine/rotation/bronze", Direction.UP, RotationEngineBlockEntity.class);
            assertConnects(site, pos, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST);
            site.machine(pos, "crank", Direction.DOWN, CrankBlockEntity.class);
            assertConnects(site, pos, Direction.DOWN);
            site.gearbox(pos, "bronze");
            assertConnects(site, pos, Direction.values());
            // Heat does not turn anything.
            site.site().place(pos, "oven/steel", BlockEntity.class);
            assertConnects(site, pos);
        });
    }

    private static void assertConnects(RotationSite site, BlockPos pos, Direction... expected) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            site.build("axle/medium/bronze", pos, side);
            assertEquals(List.of(expected).contains(side), site.isConnected(beside, side.getOpposite()),
                    site.site().level.getBlockState(pos) + " " + side);
            site.site().level.removeBlock(beside, false);
        }
    }

    /** Each piece uses up everything for one tick before it turns the next one. */
    @Test
    void rotationTravelsOneBlockPerTick(MinecraftServer server) {
        RotationSite.on(server, site -> {
            AxleBlockEntity[] row = site.row(site.center().west(2), Direction.EAST, 5, "small/bronze");
            assertEquals(0, turn(row[0], 16, 1), "It is too new");
            for (int tick = 0; tick < 5; tick++) {
                site.site().tick(1, row);
                assertEquals(1, turn(row[0], 16, 1));
                for (int i = 0; i < 5; i++) {
                    assertEquals(i < tick ? AxleRotation.COUNTERCLOCKWISE : AxleRotation.NONE, site.rotationAt(row[i].getBlockPos()));
                }
            }
            site.site().tick(1, row);
            assertEquals(0, turn(row[0], -16, 1), "Nothing is at the end");
            site.site().tick(1, row);
            assertEquals(AxleRotation.CLOCKWISE, site.rotationAt(row[4].getBlockPos()));
            assertEquals(0, row[4].energyLastTick());

            for (int tick = 0; tick < 10; tick++) site.site().tick(1, row);
            assertEquals(AxleRotation.NONE, site.rotationAt(row[0].getBlockPos()));
        });
    }

    @Test
    void rotationGoesThroughWithoutLoss(MinecraftServer server) {
        RotationSite.on(server, site -> {
            AxleBlockEntity[] row = site.row(site.center().west(2), Direction.EAST, 4, "small/bronze");
            RotationEngineBlockEntity engine = site.machine(site.center().east(2), "engine/rotation/bronze", Direction.UP, RotationEngineBlockEntity.class);
            for (int tick = 0; tick < 5; tick++) {
                assertEquals(0, engine.process().energy(), "The first four ticks set the axles in motion");
                site.site().tick(1, row);
                turn(row[0], 32, 1);
            }
            assertEquals(32, engine.process().energy());
            site.site().tick(1, row);
            assertEquals(32, row[0].energyLastTick());
            assertEquals(32, row[3].energyLastTick());
        });
    }

    /** A small bronze axle stands 64 RU and two packets. */
    @Test
    void breaksWhenItIsTooMuch(MinecraftServer server) {
        for (long[] tooMuch : new long[][] {{65, 1}, {-65, 1}, {16, 3}}) {
            RotationSite.on(server, site -> {
                AxleBlockEntity axle = site.row(site.center(), Direction.EAST, 1, "small/bronze")[0];
                site.site().tick(1, axle);
                // Getting it going uses up everything, so it has to carry that.
                var dropped = site.site().itemsDroppedBy(() -> assertEquals(tooMuch[1], turn(axle, tooMuch[0], tooMuch[1])));
                assertTrue(axle.isRemoved());
                assertTrue(site.site().level.getBlockState(site.center()).isAir());
                assertEquals("gregtech:axle/small/bronze", dropped.getFirst().getItem().getItemHolder().getRegisteredName());
                assertEquals(1, dropped.size());
            });
        }
    }

    @Test
    void standsExactlyItsLimits(MinecraftServer server) {
        RotationSite.on(server, site -> {
            AxleBlockEntity axle = site.row(site.center(), Direction.EAST, 1, "small/bronze")[0];
            site.site().tick(1, axle);
            assertEquals(2, turn(axle, 64, 2));
            assertFalse(axle.isRemoved());
            site.site().tick(1, axle);
            assertEquals(0, turn(axle, 64, 3), "Turning without a load, it does not carry any power");
            assertFalse(axle.isRemoved());
        });
    }

    /** The strong ones stay. The weak one takes what was meant for the others with it. */
    @Test
    void onlyTheWeakestPieceBreaks(MinecraftServer server) {
        RotationSite.on(server, site -> {
            AxleBlockEntity[] strong = site.row(site.center().west(2), Direction.EAST, 5, "medium/steel");
            AxleBlockEntity weak = site.row(site.center(), Direction.EAST, 1, "medium/bronze")[0];
            AxleBlockEntity[] all = {strong[0], strong[1], weak, strong[3], strong[4]};
            for (int tick = 0; tick < 8; tick++) {
                site.site().tick(1, all);
                turn(all[0], 64, 1);
            }
            site.site().tick(1, all);
            assertEquals(1, turn(all[0], 65, 1));
            assertTrue(weak.isRemoved());
            for (AxleBlockEntity axle : new AxleBlockEntity[] {all[0], all[1], all[3], all[4]}) assertFalse(axle.isRemoved());
        });
    }

    /** Nine sixteenths wide, so there are three and a half on either side. */
    @Test
    void shapesFollowTheConnections(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            site.row(pos, Direction.EAST, 1, "medium/bronze");
            var state = site.site().level.getBlockState(pos);
            AABB expected = new AABB(0, 3.5 / 16, 3.5 / 16, 1, 12.5 / 16, 12.5 / 16);
            assertEquals(expected, state.getShape(site.site().level, pos).bounds());
            assertEquals(expected, state.getCollisionShape(site.site().level, pos).bounds());
        });
    }

    private static long turn(AxleBlockEntity axle, long speed, long packets) {
        return axle.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, speed, packets, false);
    }
}
