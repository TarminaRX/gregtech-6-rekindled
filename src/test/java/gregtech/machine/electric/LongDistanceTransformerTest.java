package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Long distance transformers and their wires in a world. */
@ExtendWith(EphemeralTestServerProvider.class)
class LongDistanceTransformerTest {
    private static final int LENGTH = 6;

    /** From west to east: a transformer, five blocks of wire, another transformer, and a motor that takes what arrives. */
    private record Line(ElectricSite site, LongDistanceTransformerBlockEntity from, LongDistanceTransformerBlockEntity to, ElectricConverterBlockEntity motor) {
        static Line build(ElectricSite site, String voltage, int wire) {
            BlockPos start = site.center().west(4);
            for (int i = 1; i < LENGTH; i++) set(site, start.east(i), GTPowerItems.longDistanceWires().get(wire).block().get());
            var from = transformer(site, start, voltage);
            var to = transformer(site, start.east(LENGTH), voltage);
            return new Line(site, from, to, site.machine(start.east(LENGTH + 1), "motor/electric/" + voltage, Direction.EAST, ElectricConverterBlockEntity.class));
        }

        long insert(long size, long packets) {
            return site.insert(from.getBlockPos(), Direction.WEST, EnergyType.ELECTRICITY, size, packets);
        }

        LongDistanceActivity look() {
            return site.state(from.getBlockPos()).getValue(LongDistanceTransformerBlock.ACTIVITY);
        }
    }

    private static void set(ElectricSite site, BlockPos pos, Block block) {
        site.site().level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static LongDistanceTransformerBlockEntity transformer(ElectricSite site, BlockPos pos, String voltage) {
        var transformer = site.machine(pos, "long_distance_transformer/" + voltage, Direction.WEST, LongDistanceTransformerBlockEntity.class);
        // The game does this at the start of its next tick, which the test server does not have.
        transformer.onLoad();
        return transformer;
    }

    @Test
    void allOfThemExist(MinecraftServer server) {
        assertEquals(5, GTPowerItems.longDistanceTransformers().size());
        assertEquals(16, GTPowerItems.longDistanceWires().size());
        List<Integer> tiers = List.of(4, 4, 5, 6, 6, 6, 6, 6, 7, 7, 7, 7, 8, 8, 8, 8);
        for (int meta = 0; meta < tiers.size(); meta++) {
            var wire = GTPowerItems.longDistanceWires().get(meta);
            assertEquals(16L << 2 * tiers.get(meta), wire.block().get().maxVoltage());
            assertEquals(Set.of(wire.block().asItem()), OldItems.find(GTPowerItems.ORIGINAL_WIRES, meta));
        }
    }

    @Test
    void currentArrivesBehindTheOtherEnd(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Line line = Line.build(site, "ev", 0);
            for (Direction side : Direction.values()) {
                if (side == Direction.WEST) assertNotNull(site.receiver(line.from.getBlockPos(), side));
                else assertNull(site.receiver(line.from.getBlockPos(), side), side.toString());
            }
            assertEquals(1, line.insert(2048, 1));
            assertEquals(2048 - 64, line.motor.process().energy());
            site.tick(line.from, line.to);
            assertEquals(LongDistanceActivity.SOMETIMES, line.look());
            assertEquals(LongDistanceActivity.SOMETIMES, site.state(line.to.getBlockPos()).getValue(LongDistanceTransformerBlock.ACTIVITY));

            // The motor has room for two more, and nothing is taken that it does not get.
            line.motor.process().clear();
            assertEquals(3, line.insert(2048, 50));
            assertEquals(3 * (2048 - 64), line.motor.process().energy());
            assertEquals(0, line.insert(2048, 50));
            assertEquals(0, line.to.insert(EnergyType.ELECTRICITY, 2048, 1, false), "The target cannot send");

            // The test server has no texts that are created at startup.
            site.use(GTTools.MAGNIFYING_GLASS.get(), line.to.getBlockPos(), Direction.UP);
            assertEquals("message.gregtech.pipeline.is_target", site.messages().getFirst());
            site.use(GTTools.MAGNIFYING_GLASS.get(), line.from.getBlockPos(), Direction.UP);
            assertEquals("message.gregtech.pipeline.has_target", site.messages().getFirst());
            line.motor.process().clear();
            line.from.switchOn(false);
            assertEquals(0, line.insert(2048, 1));
            for (int i = 0; i < 64; i++) site.tick(line.from);
            assertEquals(LongDistanceActivity.NONE, line.look());
        });
    }

    @Test
    void aCutWireCarriesNothingUntilItIsMended(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Line line = Line.build(site, "ev", 1);
            assertEquals(1, line.insert(2048, 1));
            BlockPos middle = line.from.getBlockPos().east(3);
            set(site, middle, Blocks.AIR);
            line.motor.process().clear();
            assertEquals(0, line.insert(2048, 1));
            // Another kind of wire does not connect, even if it is for the same voltage.
            set(site, middle, GTPowerItems.longDistanceWires().getFirst().block().get());
            assertEquals(0, line.insert(2048, 1));
            set(site, middle, GTPowerItems.longDistanceWires().get(1).block().get());
            assertEquals(1, line.insert(2048, 1));
            assertEquals(2048 - 64, line.motor.process().energy());
        });
    }

    @Test
    void weakPacketsAreLostAndStrongOnesOnlyMakeNoise(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Line line = Line.build(site, "ev", 0);
            assertEquals(4, line.insert(1023, 4));
            assertEquals(4, line.insert(4097, 4));
            assertEquals(0, line.motor.process().energy());
            // Too little would arrive, so it does not leave.
            assertEquals(0, line.insert(1024, 4));
            assertEquals(1, line.insert(1088, 1));
            assertEquals(1024, line.motor.process().energy());
        });
    }

    @Test
    void tooMuchVoltageBurnsTheWholeWire(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Line line = Line.build(site, "iv", 0);
            assertEquals(1, line.from.insert(EnergyType.ELECTRICITY, 8192, 1, true));
            assertTrue(site.state(line.from.getBlockPos().east()).getBlock() instanceof LongDistanceWireBlock, "That was only a question");
            assertEquals(1, line.insert(8192, 1));
            for (int i = 1; i < LENGTH; i++) {
                assertTrue(!(site.state(line.from.getBlockPos().east(i)).getBlock() instanceof LongDistanceWireBlock), "Block " + i);
            }
            assertEquals(0, line.motor.process().energy());
            assertEquals(0, line.insert(8192, 1));
        });
    }

    /** The back of the last one of four leads into the front of the first. In the original this never ends well. */
    @Test
    void aRingComesToAnEnd(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos west = site.center();
            var wire = GTPowerItems.longDistanceWires().getFirst().block().get();
            // Going east at the bottom and back west at the top: transformer, wire, transformer on each level.
            LongDistanceTransformerBlockEntity[] ends = new LongDistanceTransformerBlockEntity[4];
            for (int level = 0; level < 2; level++) {
                Direction travel = level == 0 ? Direction.EAST : Direction.WEST;
                BlockPos start = level == 0 ? west : west.above().east(2);
                set(site, start.relative(travel), wire);
                for (int end = 0; end < 2; end++) {
                    BlockPos pos = start.relative(travel, 2 * end);
                    ends[2 * level + end] = site.machine(pos, "long_distance_transformer/ev", travel.getOpposite(), LongDistanceTransformerBlockEntity.class);
                    ends[2 * level + end].onLoad();
                }
            }
            // Cables around both ends of the ring.
            site.wire(west.east(3), "wire_gt01/aluminium", Direction.WEST, Direction.UP);
            site.wire(west.east(3).above(), "wire_gt01/aluminium", Direction.WEST, Direction.DOWN);
            site.wire(west.west(), "wire_gt01/aluminium", Direction.EAST, Direction.UP);
            site.wire(west.west().above(), "wire_gt01/aluminium", Direction.EAST, Direction.DOWN);
            assertEquals(0, ends[0].insert(EnergyType.ELECTRICITY, 2048, 1, false), "Nobody uses it");
        });
    }
}
