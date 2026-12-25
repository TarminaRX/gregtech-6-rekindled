package gregtech.machine.flux;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.ConverterKind;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricEngineBlock;
import gregtech.machine.electric.ElectricEngineBlockEntity;
import gregtech.machine.electric.ElectricMotorBlock;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.electric.PlainConverterBlock;
import gregtech.machine.rotation.TurbineMotion;
import gregtech.registry.GTFluxMachines;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import gregtech.wire.laser.LaserWireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Flux machines and laser absorbers in the world, next to each other and next to a machine of another mod. */
@ExtendWith(EphemeralTestServerProvider.class)
class FluxMachinesTest {
    private static IEnergyStorage flux(ElectricSite site, BlockPos pos, Direction side) {
        return site.site().level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
    }

    private static EnergyStorage foreign(ElectricSite site, BlockPos pos, int capacity) {
        EnergyStorage storage = ForeignStorage.empty(capacity, capacity);
        site.site().level.setBlockAndUpdate(pos, ForeignStorage.BLOCK.defaultBlockState());
        return storage;
    }

    @Test
    void allOfThemExist(MinecraftServer server) {
        assertEquals(6 * 5, GTFluxMachines.converters().count());
        assertEquals(5, GTFluxMachines.engines().size());
        assertEquals(5, GTPowerItems.laserAbsorbers().size());
        GTFluxMachines.machines().forEach(block -> assertEquals(Set.of(block.asItem()), OldItems.find(OldItems.MACHINES, block.get().definition().id())));
        for (ConverterKind kind : ConverterKind.FLUX) {
            assertEquals(List.of("lead", "invar", "electrum", "enderium_base", "enderium"), GTFluxMachines.converters(kind).stream()
                    .map(block -> block.getId().getPath().substring(kind.path().length() + 1)).toList());
        }
    }

    /** What other mods see: where flux goes in, and where it only comes out. */
    @Test
    void theRightSidesAreOpen(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            assertSides(site, "flux_dynamo/lead", Set.of(), Set.of(Direction.EAST));
            assertSides(site, "flux_motor/lead", Set.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST), Set.of());
            assertSides(site, "flux_heater/lead", Set.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST), Set.of());
            assertSides(site, "flux_laser/lead", Set.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST), Set.of());
            assertSides(site, "flux_cooler/lead", Set.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH), Set.of());
            assertSides(site, "flux_magnet/lead", Set.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH), Set.of());
            assertSides(site, "flux_engine/lead", Set.of(Direction.WEST), Set.of());
            assertSides(site, "motor/electric/lv", Set.of(), Set.of());
            assertSides(site, "engine/electric/lv", Set.of(), Set.of());
        });
    }

    private static void assertSides(ElectricSite site, String id, Set<Direction> inputs, Set<Direction> outputs) {
        site.machine(site.center(), id, Direction.EAST, BlockEntity.class);
        for (Direction side : Direction.values()) {
            IEnergyStorage storage = flux(site, site.center(), side);
            assertEquals(inputs.contains(side) || outputs.contains(side), storage != null, id + " " + side);
            if (storage == null) continue;
            assertEquals(inputs.contains(side), storage.canReceive());
            assertEquals(outputs.contains(side), storage.canExtract());
            assertEquals(0, storage.extractEnergy(1_000, false));
        }
        assertNull(flux(site, site.center(), null));
    }

    @Test
    void aForeignMachineHeatsAnOven(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var heater = site.machine(pos, "flux_heater/lead", Direction.UP, ElectricConverterBlockEntity.class);
            var oven = site.site().place(pos.above(), "oven/steel", BasicMachineBlockEntity.class);
            IEnergyStorage input = flux(site, pos, Direction.NORTH);
            assertEquals(256, input.receiveEnergy(100_000, true));
            assertEquals(0, input.getEnergyStored(), "That was only a question");
            // In small portions, none of which is too weak.
            for (int i = 0; i < 128; i++) assertEquals(1, input.receiveEnergy(1, false));
            assertEquals(128, input.getEnergyStored());
            assertEquals(256, input.getMaxEnergyStored());
            site.tick(heater);
            // 128 RF are worth 32 HU, and half of that is lost.
            assertEquals(16, oven.process().state().storedEnergy());
            assertEquals(0, input.getEnergyStored());
            assertTrue(site.state(pos).getValue(PlainConverterBlock.ACTIVE));

            heater.switchOn(false);
            assertEquals(0, input.receiveEnergy(128, false));
            site.tick(heater);
            assertFalse(site.state(pos).getValue(PlainConverterBlock.ACTIVE));
            var loaded = new ElectricConverterBlockEntity(pos, heater.getBlockState());
            loaded.loadWithComponents(heater.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertFalse(loaded.isSwitchedOn());
        });
    }

    @Test
    void aDynamoFillsAForeignMachine(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var dynamo = site.machine(pos, "flux_dynamo/lead", Direction.EAST, ElectricConverterBlockEntity.class);
            EnergyStorage storage = foreign(site, pos.east(), 1_000);
            for (int tick = 1; tick <= 11; tick++) {
                assertEquals(1, site.insert(pos, Direction.WEST, EnergyType.ROTATION, 32, 1));
                site.tick(dynamo);
                assertEquals(88 * tick, storage.getEnergyStored());
            }
            site.insert(pos, Direction.WEST, EnergyType.ROTATION, 32, 1);
            site.tick(dynamo);
            assertEquals(1_000, storage.getEnergyStored(), "The rest is lost");
        });
    }

    /** The original gives flux whenever a piston pushes, but nothing when it pulls. */
    @Test
    void enginesPumpFluxIntoForeignMachines(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (String id : List.of("flux_engine/lead", "engine/electric/lv")) {
                BlockPos pos = site.center();
                var engine = site.machine(pos, id, Direction.EAST, ElectricEngineBlockEntity.class);
                EnergyStorage storage = foreign(site, pos.east(), 1_000_000);
                boolean isFlux = id.startsWith("flux");
                long taken = 0;
                int pushes = 0;
                for (int tick = 0; tick < 640; tick++) {
                    if (isFlux) taken += flux(site, pos, Direction.WEST).receiveEnergy(128, false);
                    else taken += 4 * 32 * site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 1);
                    int before = storage.getEnergyStored();
                    site.tick(engine);
                    int given = storage.getEnergyStored() - before;
                    assertTrue(given == 0 || given == 64, given + " RF");
                    if (given > 0) pushes++;
                }
                assertEquals(320, pushes, 40, "Half of the time it pulls");
                assertTrue(storage.getEnergyStored() * 3L < taken, "A quarter of " + taken + " RF is left");
            }
        });
    }

    @Test
    void enginesCanBeSetAndSwitchedOff(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var engine = site.machine(pos, "flux_engine/lead", Direction.EAST, ElectricEngineBlockEntity.class);
            site.use(GTTools.SCREWDRIVER.get(), pos, Direction.UP);
            assertEquals(List.of("Input: 136", "Output: 17"), site.messages());
            // A selector cover can choose every other setting.
            engine.adjust(7);
            assertEquals(15, site.state(pos).getValue(ElectricEngineBlock.SETTING));
            assertEquals(7, engine.setting());
            engine.adjust(15);
            assertEquals(31, site.state(pos).getValue(ElectricEngineBlock.SETTING));
            assertEquals(32, engine.process().strength());
            engine.switchOn(false);
            assertEquals(0, flux(site, pos, Direction.WEST).receiveEnergy(128, false));
            site.use(GTTools.MAGNIFYING_GLASS.get(), pos, Direction.UP);
            assertEquals("Stopped", site.messages().getFirst());
        });
    }

    @Test
    void motorsTurnBothWays(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var motor = site.machine(pos, "flux_motor/lead", Direction.EAST, ElectricConverterBlockEntity.class);
            var dynamo = site.machine(pos.east(), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            assertEquals(256, flux(site, pos, Direction.UP).receiveEnergy(1_000, false));
            site.tick(motor);
            assertEquals(32, dynamo.process().energy());
            assertEquals(TurbineMotion.CLOCKWISE_FAST, site.state(pos).getValue(ElectricMotorBlock.MOTION));
            site.use(GTTools.MONKEY_WRENCH.get(), pos, Direction.UP);
            assertEquals(List.of("Counterclockwise"), site.messages());
            flux(site, pos, Direction.UP).receiveEnergy(128, false);
            site.tick(motor);
            assertEquals(TurbineMotion.COUNTERCLOCKWISE_SLOW, site.state(pos).getValue(ElectricMotorBlock.MOTION));
            assertTrue(dynamo.process().isNegative());
        });
    }

    /**
     * A ring of four dynamos and four motors, each of which feeds the next. Whatever energy it starts with is gone after a few
     * rounds, and it never has more than it had before.
     */
    @Test
    void aRingOfDynamosAndMotorsRunsDown(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (String metal : List.of("lead", "enderium")) {
                BlockPos start = site.center();
                Direction direction = Direction.EAST;
                ElectricConverterBlockEntity[] ring = new ElectricConverterBlockEntity[8];
                BlockPos pos = start;
                for (int i = 0; i < ring.length; i++) {
                    boolean isDynamo = i % 2 == 0;
                    // Shafts go straight into dynamos, so only the motors are in the corners.
                    if (!isDynamo) direction = direction.getClockWise();
                    ring[i] = site.machine(pos, (isDynamo ? "flux_dynamo/" : "flux_motor/") + metal, direction, ElectricConverterBlockEntity.class);
                    pos = pos.relative(direction);
                }
                assertEquals(start, pos, "It is closed");
                long most = ring[0].process().input().maximum();
                assertEquals(1, site.insert(start, Direction.WEST, EnergyType.ROTATION, most, 1));
                long before = 4 * most;
                boolean moved = false;
                for (int tick = 0; tick < 40; tick++) {
                    // Against the direction of the energy, so that each step takes a tick of its own.
                    for (int i = ring.length - 1; i >= 0; i--) site.site().tick(1, ring[i]);
                    long inside = 0;
                    for (int i = 0; i < ring.length; i++) inside += (i % 2 == 0 ? 4 : 1) * ring[i].process().energy();
                    assertTrue(inside <= before, before + " RF became " + inside);
                    moved |= inside > 0;
                    before = inside;
                }
                assertTrue(moved, "It did turn");
                assertEquals(0, before);
            }
        });
    }

    /** An engine that runs on flux gives less of it than it takes, and machines of this mod never take strokes for flux. */
    @Test
    void enginesDoNotFeedFluxMachines(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var engine = site.machine(pos, "flux_engine/lead", Direction.EAST, ElectricEngineBlockEntity.class);
            var other = site.machine(pos.east(), "flux_engine/lead", Direction.EAST, ElectricEngineBlockEntity.class);
            var heater = site.machine(pos.east().above(), "flux_heater/lead", Direction.EAST, ElectricConverterBlockEntity.class);
            var above = site.machine(pos.above(), "flux_engine/lead", Direction.EAST, ElectricEngineBlockEntity.class);
            for (int tick = 0; tick < 100; tick++) {
                flux(site, pos, Direction.WEST).receiveEnergy(128, false);
                flux(site, pos.above(), Direction.WEST).receiveEnergy(128, false);
                site.tick(engine, above);
                assertEquals(0, other.process().energy());
            }
            assertEquals(0, heater.process().energy());
        });
    }

    /** From flux to light, through a wire around nothing, and back to electricity. */
    @Test
    void lightGoesThroughAWireIntoAnAbsorber(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var laser = site.machine(pos, "flux_laser/lead", Direction.EAST, ElectricConverterBlockEntity.class);
            site.build("laser_fiber_wire", pos, Direction.EAST);
            BlockPos wire = pos.east();
            assertTrue(site.isConnected(wire, Direction.WEST), "It attaches to the front of a flux laser");
            var absorber = site.machine(wire.east(), "laser_absorber/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            site.use(GTTools.WIRE_CUTTER.get(), wire, Direction.EAST);
            assertTrue(site.isConnected(wire, Direction.EAST), "And to the back of an absorber");
            ((LaserWireBlockEntity) site.site().level.getBlockEntity(wire)).onLoad();
            var motor = site.machine(wire.east(2), "motor/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);

            flux(site, pos, Direction.UP).receiveEnergy(256, false);
            site.tick(laser);
            assertEquals(32, absorber.process().energy(), "256 RF make 32 LU");
            site.tick(absorber);
            assertEquals(16, motor.process().energy(), "Those make 16 EU");
            assertTrue(site.state(wire.east()).getValue(PlainConverterBlock.ACTIVE));
        });
    }

    /** Lasers and absorbers lose three quarters in each round. */
    @Test
    void lasersAndAbsorbersRunDown(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            // The absorber gives its electricity to the side of the laser, and the light is carried by hand.
            var laser = site.machine(pos, "laser/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            var absorber = site.machine(pos.north(), "laser_absorber/lv", Direction.SOUTH, ElectricConverterBlockEntity.class);
            laser.insert(EnergyType.ELECTRICITY, 64, 1, false);
            long most = 64;
            for (int tick = 0; tick < 20; tick++) {
                site.tick(laser);
                long light = most / 2;
                absorber.insert(EnergyType.LIGHT, light, light > 0 ? 1 : 0, false);
                site.tick(absorber);
                assertTrue(laser.process().energy() <= most / 4, laser.process().energy() + " of " + most);
                most = laser.process().energy();
            }
            assertEquals(0, most);
        });
    }

    /** Steam engines as well, whatever drives the piston. */
    @Test
    void steamEnginesPumpFluxToo(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var engine = site.machine(pos, "engine/steam/bronze", Direction.EAST, gregtech.machine.steam.SteamEngineBlockEntity.class);
            EnergyStorage storage = foreign(site, pos.east(), 1_000_000);
            var steam = new net.neoforged.neoforge.fluids.FluidStack(gregtech.registry.GTFluids.get("steam"), 1_000);
            for (int tick = 0; tick < 400; tick++) {
                engine.fluidAccess(Direction.WEST).fill(steam, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                site.tick(engine);
            }
            assertTrue(storage.getEnergyStored() > 0);
        });
    }
}
