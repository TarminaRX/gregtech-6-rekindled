package gregtech.machine.rotation;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.registry.GTRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Transformers and rotation engines. */
@ExtendWith(EphemeralTestServerProvider.class)
class RotationConverterTest {
    @Test
    void theirNumbersFollowARule(MinecraftServer server) {
        assertEquals(13, GTRotation.transformers().size());
        GTRotation.transformers().forEach(transformer -> {
            ConverterProcess process = transformer.get().createProcess();
            assertEquals(4, process.packets());
            assertEquals(process.input().recommended(), process.output().recommended() * 4);
        });
        assertEquals(13, GTRotation.rotationEngines().size());
        GTRotation.rotationEngines().forEach(engine -> {
            ConverterProcess process = engine.get().createProcess();
            assertEquals(1, process.packets());
            assertEquals(process.input().recommended(), process.output().recommended() * 2);
        });
    }

    @Test
    void aTransformerSlowsDownOrSpeedsUp(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            var transformer = site.machine(pos, "transformer/rotation/bronze", Direction.WEST, RotationTransformerBlockEntity.class);
            AxleBlockEntity fast = site.row(pos.west(), Direction.EAST, 1, "medium/bronze")[0];
            AxleBlockEntity slow = site.row(pos.east(), Direction.EAST, 1, "medium/bronze")[0];
            for (int tick = 0; tick < 80; tick++) {
                fast.energyReceiver(Direction.WEST).insert(EnergyType.ROTATION, -32, 1, false);
                site.site().tick(1, fast, transformer, slow);
            }
            assertEquals(32, fast.energyLastTick());
            assertEquals(AxleRotation.CLOCKWISE, site.rotationAt(slow.getBlockPos()), "It keeps the direction");
            var state = site.site().level.getBlockState(pos);
            assertTrue(state.getValue(RotationConverterBlock.ACTIVE));
            assertTrue(state.getValue(RotationTransformerBlock.COUNTERCLOCKWISE));

            assertEquals(InteractionResult.SUCCESS, site.monkeyWrench(pos, Direction.UP));
            assertTrue(transformer.process().isReversed());
            assertNull(receiver(site, pos, Direction.WEST));
            for (int tick = 0; tick < 10; tick++) {
                slow.energyReceiver(Direction.EAST).insert(EnergyType.ROTATION, 8, 4, false);
                site.site().tick(1, slow, transformer, fast);
            }
            assertEquals(32, slow.energyLastTick());
            assertEquals(AxleRotation.CLOCKWISE, site.rotationAt(fast.getBlockPos()), "It is turned from the other end now");
        });
    }

    /** While one end pushes, the other one pulls. They swap every 16 ticks. */
    @Test
    void aRotationEngineBlowsIntoCruciblesAtBothEnds(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            var engine = site.machine(pos, "engine/rotation/bronze", Direction.EAST, RotationEngineBlockEntity.class);
            assertNull(receiver(site, pos, Direction.EAST));
            assertNull(receiver(site, pos, Direction.WEST));
            assertNotNull(receiver(site, pos, Direction.UP));
            var front = site.site().place(pos.east(), "crucible/ceramic", CrucibleBlockEntity.class);
            var back = site.site().place(pos.west(), "crucible/ceramic", CrucibleBlockEntity.class);

            for (int tick = 0; tick < 5; tick++) turnOnce(site, engine);
            assertTrue(hasAir(back));
            assertFalse(hasAir(front));
            for (int tick = 0; tick < 16; tick++) turnOnce(site, engine);
            assertTrue(hasAir(front));
        });
    }

    @Test
    void aReversedTransformerStaysReversed(MinecraftServer server) {
        RotationSite.on(server, site -> {
            var transformer = site.machine(site.center(), "transformer/rotation/steel", Direction.UP, RotationTransformerBlockEntity.class);
            transformer.reverse();
            transformer.process().insert(32, 1, false, transformer);
            var loaded = new RotationTransformerBlockEntity(site.center(), transformer.getBlockState());
            loaded.loadWithComponents(transformer.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertTrue(loaded.process().isReversed());
            assertEquals(32, loaded.process().energy());
        });
    }

    private static void turnOnce(RotationSite site, RotationEngineBlockEntity engine) {
        receiver(site, site.center(), Direction.UP).insert(EnergyType.ROTATION, 32, 1, false);
        site.site().tick(1, engine);
    }

    private static boolean hasAir(CrucibleBlockEntity crucible) {
        return crucible.process().contents().materials().stream().anyMatch(material -> material.name().equals("Air"));
    }

    private static EnergyReceiver receiver(RotationSite site, BlockPos pos, Direction side) {
        return site.site().level.getCapability(GTCapabilities.ENERGY_RECEIVER, pos, side);
    }
}
