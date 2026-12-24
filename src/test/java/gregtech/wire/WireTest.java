package gregtech.wire;

import gregtech.energy.EnergyType;
import gregtech.energy.VoltageTier;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.rotation.ConverterProcess;
import gregtech.material.MaterialCatalog;
import gregtech.pipe.ConnectorBlock;
import gregtech.registry.GTTools;
import gregtech.registry.GTWires;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wires in the world. What current does in them is compared with the original in {@code WireRouteTest}. */
@ExtendWith(EphemeralTestServerProvider.class)
class WireTest {
    /** The numbers come from a rule in the original, see {@code addElectricWires}. */
    @Test
    void allWiresOfTheOriginalExist(MinecraftServer server) {
        assertEquals(620, GTWires.wires().count());
        assertEquals(16 + 5, GTWires.byForm().size());
        GTWires.wires().map(wire -> wire.get().type()).forEach(type -> {
            int amount = Integer.parseInt(type.form().name().replaceAll("\\D", ""));
            WireType single = GTWires.find(MaterialCatalog.get().form("wireGt01"), type.material()).orElseThrow().get().type();
            assertEquals(single.amperage() * amount, type.amperage(), type.path());
            assertEquals(single.voltage(), type.voltage());
            assertEquals(type.insulated(), !type.hurtsOnTouch() && !type.material().name().matches("Graphene|Superconductor"));
            assertEquals(type.definition().displayName(), amount + "x " + type.material().displayName() + (type.insulated() ? " Cable" : " Wire"));
        });
        WireType tin = type("cable_gt04/tin");
        assertEquals(32, tin.voltage());
        assertEquals(4, tin.amperage());
        assertEquals(1, tin.loss());
        assertEquals(8, tin.diameter());
        assertEquals(2, type("wire_gt01/tin").loss());
    }

    @Test
    void voltagesHaveNames(MinecraftServer server) {
        assertEquals("LV", VoltageTier.nameOf(VoltageTier.atMost(64)));
        assertEquals("ULV", VoltageTier.nameOf(VoltageTier.atMost(1)));
        assertEquals("XV", VoltageTier.nameOf(VoltageTier.atMost(8_589_934_592L)));
        assertEquals(0, VoltageTier.atLeast(8));
        assertEquals(1, VoltageTier.atLeast(9));
        assertEquals(1, VoltageTier.atLeast(-32));
        assertEquals(16, VoltageTier.atLeast(Long.MAX_VALUE));
    }

    @Test
    void aWireCutterConnects(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            site.wire(pos, "wire_gt01/tin");
            site.build("cable_gt02/copper", pos, Direction.EAST);
            assertTrue(site.isConnected(pos, Direction.EAST));
            assertTrue(site.isConnected(pos.east(), Direction.WEST));

            assertEquals(InteractionResult.PASS, site.use(GTTools.WRENCH.get(), pos, Direction.EAST));
            assertTrue(site.isConnected(pos, Direction.EAST), "A wrench does nothing");
            assertEquals(InteractionResult.SUCCESS, site.use(GTTools.WIRE_CUTTER.get(), pos, Direction.EAST));
            assertFalse(site.isConnected(pos, Direction.EAST));
            assertFalse(site.isConnected(pos.east(), Direction.WEST));

            // An axle and a pipe are no neighbours for a wire, and neither is a machine that runs on heat.
            for (String block : new String[] {"axle/small/bronze", "fluid_pipe/small/copper", "oven/steel"}) {
                site.site().place(pos.above(), block, BlockEntity.class);
                site.use(GTTools.WIRE_CUTTER.get(), pos, Direction.UP);
                assertFalse(site.isConnected(pos, Direction.UP), block);
            }
        });
    }

    @Test
    void currentGoesAsFarAsItsVoltage(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            ConverterProcess motor = motor(site, site.center().east(4), "lv");
            WireBlockEntity[] row = site.row(site.center().west(4), Direction.EAST, 8, "wire_gt02/tin");
            assertEquals(2, send(site, row[0], 32, 2));
            assertEquals((32 - 8 * 2) * 2, motor.energy());
            site.tick();
            assertEquals(30 * 2, row[0].powerLastTick());
            assertEquals(16 * 2, row[7].powerLastTick());
            assertEquals(0, send(site, row[0], 16, 1), "Nothing is left of it at the end");
            site.tick();
            assertEquals(0, row[0].powerLastTick());
        });
    }

    /** Whatever changes in a network counts for the very next packet, although wires remember the way. */
    @Test
    void networksCanBeRebuilt(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos start = site.center().west(2);
            ConverterProcess end = motor(site, start.east(4), "mv");
            WireBlockEntity[] row = site.row(start, Direction.EAST, 4, "wire_gt01/copper");
            assertEquals(1, send(site, row[0], 128, 1));
            assertEquals(128 - 4 * 2, end.energy());

            site.site().level.removeBlock(start.east(2), false);
            assertEquals(0, send(site, row[0], 128, 1));
            site.wire(start.east(2), "cable_gt01/copper", Direction.EAST, Direction.WEST);
            site.tick();
            end.clear();
            assertEquals(1, send(site, row[0], 128, 1));
            assertEquals(128 - 3 * 2 - 1, end.energy());

            // A branch that comes first gets everything, also if its consumer is built later.
            site.use(GTTools.WIRE_CUTTER.get(), start.east(), Direction.UP);
            assertTrue(site.isConnected(start.east(), Direction.UP));
            site.tick();
            end.clear();
            assertEquals(1, send(site, row[0], 128, 1));
            assertEquals(121, end.energy());
            ConverterProcess above = motor(site, start.east().above(), "mv");
            site.tick();
            assertEquals(1, send(site, row[0], 128, 1));
            assertEquals(124, above.energy());
            assertEquals(121, end.energy());
            // Until it is cut off.
            site.use(GTTools.WIRE_CUTTER.get(), start.east(), Direction.NORTH);
            site.site().level.setBlockAndUpdate(start.east(),
                    ConnectorBlock.withConnection(site.state(start.east()), Direction.UP, false));
            site.tick();
            assertEquals(1, send(site, row[0], 128, 1));
            assertEquals(2 * 121, end.energy());
        });
    }

    @Test
    void tooMuchSetsItOnFire(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos start = site.center();
            ConverterProcess motor = motor(site, start.east(2), "lv");
            WireBlockEntity[] row = site.row(start, Direction.EAST, 2, "cable_gt01/tin");
            site.tick();
            site.tick();
            for (int i = 0; i < 16; i++) {
                assertFalse(site.site().level.getBlockTicks().hasScheduledTick(start.east(), site.state(start.east()).getBlock()));
                motor.clear();
                assertEquals(3, send(site, row[0], 32, 3), "All of it is lost");
                site.tick();
            }
            for (WireBlockEntity wire : row) {
                BlockPos pos = wire.getBlockPos();
                assertTrue(site.site().level.getBlockTicks().hasScheduledTick(pos, site.state(pos).getBlock()));
                site.site().level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                site.state(pos).tick(site.site().level, pos, site.site().level.random);
                assertTrue(site.state(pos).is(Blocks.FIRE), "Nothing is left but fire");
            }
        });
    }

    @Test
    void bareWiresGiveShocks(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            motor(site, site.center().east(), "lv");
            assertEquals(4, damageFrom(site, "wire_gt04/tin", 32, 1));
            assertEquals(8, damageFrom(site, "wire_gt04/tin", 32, 4));
            assertEquals(0, damageFrom(site, "wire_gt04/tin", 8, 1), "Too weak to feel");
            assertEquals(0, damageFrom(site, "cable_gt04/tin", 32, 4), "Insulation helps");
            assertEquals(0, damageFrom(site, "wire_gt04/tin", 32, 0));
        });
    }

    /** One that is attached to a wire in the west or below. */
    private static ConverterProcess motor(ElectricSite site, BlockPos pos, String tier) {
        return site.machine(pos, "motor/electric/" + tier, Direction.EAST, ElectricConverterBlockEntity.class).process();
    }

    /** What a pig loses that stands in a wire. */
    private static float damageFrom(ElectricSite site, String id, long voltage, long packets) {
        WireBlockEntity wire = site.wire(site.center(), id, Direction.EAST, Direction.WEST);
        ((ElectricConverterBlockEntity) site.site().level.getBlockEntity(site.center().east())).process().clear();
        if (packets > 0) send(site, wire, voltage, packets);
        site.tick();
        Pig pig = EntityType.PIG.create(site.site().level);
        pig.setPos(Vec3.atCenterOf(site.center()));
        float before = pig.getHealth();
        site.state(site.center()).entityInside(site.site().level, site.center(), pig);
        return before - pig.getHealth();
    }

    private static long send(ElectricSite site, WireBlockEntity wire, long voltage, long packets) {
        return site.insert(wire.getBlockPos(), Direction.WEST, EnergyType.ELECTRICITY, voltage, packets);
    }

    private static WireType type(String id) {
        return GTWires.wires().map(wire -> wire.get().type()).filter(type -> type.path().equals(id)).findFirst().orElseThrow();
    }
}
