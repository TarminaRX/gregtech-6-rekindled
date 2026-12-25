package gregtech.machine.sensor;

import gregtech.GregTech;
import gregtech.cover.Gauge;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.tank.LargeCrucibleBlockEntity;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.GearboxBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.machine.storage.mass.MassStorageBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.material.MaterialAmount;
import gregtech.material.MaterialCatalog;
import gregtech.material.MaterialUnits;
import gregtech.pipe.FluidPipeBlockEntity;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSensors;
import gregtech.registry.MaterialItemLookup;
import gregtech.wire.WireBlockEntity;
import gregtech.wire.laser.LaserWireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What every sensor measures, on the machines that it is meant for and on those that it is not. */
@ExtendWith(EphemeralTestServerProvider.class)
class SensorReadingsTest {
    private static final Direction WEST = Direction.WEST;
    private static final long DISPLAY = 0xFFFF;
    private static final int LARGE_CRUCIBLE = 17304;

    private static ItemStack bronze(String form, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material("Bronze"), count);
    }

    private static MaterialAmount bronze(long units) {
        return new MaterialAmount("Bronze", units * MaterialUnits.UNIT);
    }

    @Test
    void theWorldAndTheServer(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            long before = site.site.level.getDayTime();
            site.site.level.setDayTime(24_000 * 3 + 18_500);
            assertEquals(new Gauge(30, 1440), site.read(SensorType.CHRONOMETER, pos, WEST), "Half past midnight");
            site.site.level.setDayTime(6_000);
            assertEquals(12 * 60, site.read(SensorType.CHRONOMETER, pos, WEST).value());
            site.site.level.setDayTime(before);
            Gauge light = site.read(SensorType.LUMINOMETER, pos, WEST);
            assertEquals(new Gauge(site.site.level.getMaxLocalRawBrightness(pos), 15), light);
            assertEquals(new Gauge(server.getPlayerCount(), server.getMaxPlayers()), site.read(SensorType.PLAYER_COUNTER, pos, WEST));
            SensorBlockEntity sensor = site.sensor(SensorType.TPS_METER, pos, WEST);
            assertEquals(new Gauge(2_000, 2_000), sensor.read(SensorTarget.of(sensor, 1_000)));
            assertEquals(1_000, sensor.read(SensorTarget.of(sensor, 2_000)).value(), "Twice as slow");
            assertEquals(2_000, sensor.read(SensorTarget.of(sensor, 0)).value());
        });
    }

    @Test
    void itemsOnlyCountIfTheyCanBeReached(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) site.site.level.getBlockEntity(pos);
            chest.setItem(0, new ItemStack(Items.EGG, 16));
            chest.setItem(5, bronze("ingot", 3));
            assertEquals(new Gauge(19, 27 * 64), site.read(SensorType.ITEMOMETER, pos, WEST));
            assertEquals(new Gauge(2, 27), site.read(SensorType.STACKOMETER, pos, WEST));

            site.site.level.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState());
            FurnaceBlockEntity furnace = (FurnaceBlockEntity) site.site.level.getBlockEntity(pos);
            furnace.setItem(0, new ItemStack(Items.RAW_IRON, 5));
            furnace.setItem(1, new ItemStack(Items.COAL, 7));
            assertEquals(new Gauge(5, 64), site.read(SensorType.ITEMOMETER, pos, Direction.UP));
            assertEquals(new Gauge(7, 64), site.read(SensorType.ITEMOMETER, pos, WEST));

            // An oven takes things in from some sides, and gives them away on others.
            BasicMachineBlockEntity oven = site.site.place(pos, "oven/steel", BasicMachineBlockEntity.class);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 4));
            oven.inventory().setStackInSlot(oven.inventory().outputSlot(0), new ItemStack(Items.COOKED_BEEF, 9));
            for (Direction side : Direction.values()) {
                Gauge items = site.read(SensorType.ITEMOMETER, pos, side);
                long expected = switch ((int) site.read(SensorType.STACKOMETER, pos, side).maximum()) {
                    case 0, 2 -> 13;
                    default -> items.value() == 4 ? 4 : 9;
                };
                assertEquals(expected, items.value(), side.getName());
            }

            MassStorageBlockEntity storage = site.site.place(pos, "mass_storage/bronze", MassStorageBlockEntity.class);
            storage.insert(new ItemStack(Items.COBBLESTONE, 64), false);
            storage.insert(new ItemStack(Items.COBBLESTONE, 64), false);
            assertEquals(new Gauge(128, 128), site.read(SensorType.ITEMOMETER, pos, WEST));
            assertEquals(new Gauge(1, 2), site.read(SensorType.STACKOMETER, pos, WEST));
            assertEquals(new Gauge(128, storage.block().capacity()), site.read(SensorType.PROGRESSMETER, pos, WEST));
            site.site.level.removeBlock(pos, false);
            assertEquals(SensorTarget.NOTHING, site.read(SensorType.ITEMOMETER, pos, WEST));
        });
    }

    @Test
    void weightComesInFourUnits(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) site.site.level.getBlockEntity(pos);
            chest.setItem(0, bronze("ingot", 64));
            chest.setItem(1, new ItemStack(Items.NETHER_STAR));
            double kilograms = MaterialCatalog.get().material("Bronze").weightOf(64 * MaterialUnits.UNIT) + ContentReadings.weightOf(chest.getItem(1));
            assertTrue(kilograms > 10_000 && kilograms < DISPLAY, kilograms + " kg");
            assertEquals(new Gauge((long) kilograms, DISPLAY), site.read(SensorType.MEDIUM_WEIGHTOMETER, pos, WEST));
            assertEquals((long) (kilograms / 1_000), site.read(SensorType.HEAVY_WEIGHTOMETER, pos, WEST).value());
            assertEquals(0, site.read(SensorType.SUPER_HEAVY_WEIGHTOMETER, pos, WEST).value());
            assertEquals(DISPLAY, site.read(SensorType.LIGHT_WEIGHTOMETER, pos, WEST).value(), "Off the scale");
            ItemStack nugget = bronze("nugget", 1);
            assertEquals(MaterialCatalog.get().material("Bronze").weightOf(MaterialUnits.UNIT / 9), ContentReadings.weightOf(nugget), 0.001);
            assertEquals(0, ContentReadings.weightOf(new ItemStack(Items.EGG)), 0.001);
        });
    }

    @Test
    void fluidsInTanksAndInTheWorld(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.place(pos, "drum/bronze", BarrelBlockEntity.class);
            var tank = site.site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, WEST);
            long capacity = tank.getTankCapacity(0);
            tank.fill(new FluidStack(GTFluids.get("water"), 4_321), FluidAction.EXECUTE);
            assertEquals(new Gauge(4_321, capacity), site.read(SensorType.FLUIDOMETER, pos, WEST));
            assertEquals(new Gauge(4, capacity / 1_000), site.read(SensorType.BUCKETOMETER, pos, WEST));
            assertEquals(new Gauge(0, capacity / 1_000_000), site.read(SensorType.KILO_BUCKETOMETER, pos, WEST));

            site.site.level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            assertEquals(new Gauge(1_000, 0), site.read(SensorType.FLUIDOMETER, pos, WEST));
            assertEquals(1, site.read(SensorType.BUCKETOMETER, pos, WEST).value());
            site.site.level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3));
            assertEquals(0, site.read(SensorType.FLUIDOMETER, pos, WEST).value(), "It only flows there");
            site.site.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            assertEquals(SensorTarget.NOTHING, site.read(SensorType.FLUIDOMETER, pos, WEST));
        });
    }

    @Test
    void heatAndPressure(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            CrucibleBlockEntity crucible = site.site.place(pos, "crucible/ceramic", CrucibleBlockEntity.class);
            crucible.process().add(List.of(bronze(2)), 1_500);
            assertEquals(new Gauge(crucible.process().temperature(), crucible.process().maximumTemperature()), site.read(SensorType.THERMOMETER, pos, WEST));
            assertTrue(crucible.process().temperature() > 300);
            // A thousand Gibbl for every nugget, and the sensor shows thousands.
            assertEquals(new Gauge(18, 144), site.read(SensorType.GIBBLOMETER, pos, WEST));
            assertEquals(new Gauge(0, 0), site.read(SensorType.KILO_GIBBLOMETER, pos, WEST));
            assertEquals((long) crucible.process().contents().weight(), site.read(SensorType.MEDIUM_WEIGHTOMETER, pos, WEST).value());

            SteamBoilerBlockEntity boiler = site.site.place(pos, "steam_boiler/bronze", SteamBoilerBlockEntity.class);
            assertEquals(new Gauge(0, boiler.process().capacity() / 1_000), site.read(SensorType.GIBBLOMETER, pos, WEST));

            FluidPipeBlockEntity pipe = site.site.place(pos, "fluid_pipe/medium/bronze", FluidPipeBlockEntity.class);
            assertEquals(new Gauge(pipe.temperature(), pipe.type().maxTemperature()), site.read(SensorType.THERMOMETER, pos, WEST));
            pipe.access(null).fill(new FluidStack(GTFluids.get("water"), 100), FluidAction.EXECUTE);
            assertEquals(new Gauge(0, pipe.type().capacity()), site.read(SensorType.PROGRESSMETER, pos, WEST));
            assertEquals(new Gauge(0, pipe.type().capacity() / 1_000), site.read(SensorType.GIBBLOMETER, pos, WEST));

            site.site.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            long outside = site.read(SensorType.THERMOMETER, pos, WEST).value();
            assertTrue(outside > 200 && outside < 330, outside + " K");
            assertEquals(0, site.read(SensorType.THERMOMETER, pos, WEST).maximum());
            site.site.level.setBlockAndUpdate(pos.above(), Blocks.LAVA.defaultBlockState());
            assertEquals(773, site.read(SensorType.THERMOMETER, pos, WEST).value());
        });
    }

    @Test
    void wiresAxlesAndGearboxes(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            ServerLevelData time = (ServerLevelData) site.site.level.getLevelData();
            WireBlockEntity wire = site.site.place(pos, "wire_gt04/tin", WireBlockEntity.class);
            time.setGameTime(1_000);
            wire.load().carry(32, 3, 1_000);
            time.setGameTime(1_001);
            assertEquals(new Gauge(96, 4 * 32), site.read(SensorType.ELECTROMETER, pos, WEST));
            assertEquals(SensorTarget.NOTHING, site.read(SensorType.LASEROMETER, pos, WEST));

            LaserWireBlockEntity laser = site.site.place(pos, "laser_fiber_wire", LaserWireBlockEntity.class);
            laser.load().carry(512, 2, 1_001);
            time.setGameTime(1_002);
            assertEquals(new Gauge(1_024, DISPLAY), site.read(SensorType.LASEROMETER, pos, WEST));

            AxleBlockEntity axle = site.site.place(pos, "axle/medium/bronze", AxleBlockEntity.class);
            Gauge still = site.read(SensorType.TACHOMETER, pos, WEST);
            assertEquals(0, still.value());
            var type = ((AxleBlock) axle.getBlockState().getBlock()).type();
            assertEquals(type.maximumPower() * type.maximumSpeed(), still.maximum());

            GearboxBlockEntity gearbox = site.site.place(pos, "gearbox/bronze", GearboxBlockEntity.class);
            assertEquals(new Gauge(0, gearbox.process().maximumSpeed() * 16), site.read(SensorType.TACHOMETER, pos, WEST));
        });
    }

    @Test
    void progressOfMachinesAndSpawners(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            BasicMachineBlockEntity oven = site.site.place(pos, "oven/steel", BasicMachineBlockEntity.class);
            assertEquals(new Gauge(0, 1), site.read(SensorType.PROGRESSMETER, pos, WEST));
            oven.process().start(16, 100, 1);
            oven.process().insert(16, 1, false);
            oven.process().advance();
            Gauge progress = site.read(SensorType.PROGRESSMETER, pos, WEST);
            assertEquals(100, progress.maximum());
            assertTrue(progress.value() > 0 && progress.value() < 100, progress.toString());

            site.site.level.setBlockAndUpdate(pos, Blocks.SPAWNER.defaultBlockState());
            assertEquals(new Gauge(20, Long.MAX_VALUE), site.read(SensorType.PROGRESSMETER, pos, WEST));
        });
    }

    /** Measuring one part is measuring the machine, and an extender leads to what is behind it. */
    @Test
    void largeMachinesAndExtenders(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos base = site.center();
            LargeCrucibleBlockEntity large = site.build(LARGE_CRUCIBLE, base, Direction.NORTH, LargeCrucibleBlockEntity.class);
            site.site().tick(1, large);
            assertTrue(large.formation().isFormed());
            large.interior().process().add(List.of(bronze(9)), 1_500);
            BlockPos part = MultiblockPartsNear.of(site.level(), base);
            SensorTarget target = SensorTarget.of(site.level(), part, WEST);
            assertEquals(large, target.block());
            assertEquals(large.interior().process().temperature(), SensorType.THERMOMETER.read(target).value());
            assertEquals(new Gauge(81, 27 * 16 * 9), SensorType.GIBBLOMETER.read(target));
        });
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) site.site.level.getBlockEntity(pos)).setItem(0, new ItemStack(Items.EGG, 3));
            site.site.place(pos.west(), "bridge/universal", BlockEntity.class);
            Gauge eggs = site.read(SensorType.ITEMOMETER, pos.west(), WEST);
            assertEquals(3, eggs.value());
        });
    }

    /** From the block to the redstone, with a sensor that is loaded again in between. */
    @Test
    void aSensorGivesASignal(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) site.site.level.getBlockEntity(pos);
            SensorBlockEntity sensor = site.sensor(SensorType.ITEMOMETER, pos, WEST);
            sensor.process().load(new SensorSettings(SensorProcess.Mode.GREATER, false, 10, 1));
            chest.setItem(0, new ItemStack(Items.EGG, 11));
            SensorTicker.tick(site.site.level, 7);
            assertEquals(15, site.site.level.getSignal(sensor.getBlockPos(), Direction.EAST));
            assertEquals(10, sensor.process().displayed(), "It shows what it compares with");
            var saved = sensor.saveWithoutMetadata(server.registryAccess());
            chest.setItem(0, ItemStack.EMPTY);
            SensorTicker.tick(site.site.level, 8);
            assertEquals(0, sensor.process().signal());
            sensor.loadWithComponents(saved, server.registryAccess());
            assertEquals(15, sensor.process().signal());

            SensorBlockEntity tps = site.sensor(SensorType.TPS_METER, pos, Direction.EAST);
            SensorTicker.tick(site.site.level, 21);
            assertEquals(0, tps.process().displayed(), "Only once a second");
            SensorTicker.tick(site.site.level, 40);
            assertFalse(tps.process().displayed() == 0);
            site.site.level.removeBlock(sensor.getBlockPos(), false);
            SensorTicker.tick(site.site.level, 41);
        });
    }

    @Test
    void instrumentsTellAboutWiresAndAxles(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.place(pos, "wire_gt01/tin", WireBlockEntity.class);
            assertTrue(site.use(site.player(GTSensors.ELECTROMETER.toStack()), pos, WEST).consumesAction());
            site.use(site.player(GTSensors.TACHOMETER.toStack()), pos, WEST);
            assertEquals(1, site.messages.size(), site.messages.toString());
            assertTrue(site.messages.getFirst().contains("EU") || site.messages.getFirst().contains("power_per_tick"));
            site.messages.clear();
            site.site.place(pos, "axle/small/bronze", AxleBlockEntity.class);
            assertTrue(site.use(site.player(GTSensors.TACHOMETER.toStack()), pos, WEST).consumesAction());
            assertEquals(1, site.messages.size());
        });
    }

    @Test
    void aScannerNeedsEnergy(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            site.site.place(pos, "drum/bronze", BarrelBlockEntity.class);
            ScannerItem scanner = GTSensors.SCANNER.get();
            var player = site.player(new ItemStack(scanner));
            assertTrue(site.use(player, pos, WEST).consumesAction());
            assertEquals(List.of(), site.messages, "It is empty");

            ItemStack full = scanner.full();
            assertEquals(4_096_000, scanner.stored(full));
            assertEquals(8, scanner.charge(full));
            player = site.player(full);
            site.use(player, pos, WEST);
            assertTrue(site.messages.size() > 4, site.messages.toString());
            long used = scanner.capacity() - scanner.stored(player.getMainHandItem());
            assertTrue(used > 0 && used % 512 == 0, used + " EU");
            assertEquals(7, scanner.charge(player.getMainHandItem()));

            ItemStack empty = new ItemStack(scanner);
            assertEquals(0, scanner.insert(empty, EnergyType.ELECTRICITY, 32, 1, false), "Too weak");
            assertEquals(64, scanner.insert(empty, EnergyType.ELECTRICITY, 512, 100, false));
            assertEquals(64 * 512, scanner.stored(empty));
            assertEquals(0, scanner.extract(empty, EnergyType.ELECTRICITY, 512, 1, false));
            assertEquals(2, scanner.charge(empty));

            // Every kind of machine has something to tell, and none of them breaks it.
            for (String machine : List.of("crucible/ceramic", "oven/steel", "battery_box/lv", "wire_gt01/tin", "gearbox/bronze", "mass_storage/bronze", "usb_switch")) {
                site.site.level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(GregTech.id(machine)).defaultBlockState());
                site.messages.clear();
                site.use(site.player(GTSensors.DEBUG_SCANNER.toStack()), pos, WEST);
                assertTrue(site.messages.size() > 6, machine + ": " + site.messages);
            }
        });
    }
}
