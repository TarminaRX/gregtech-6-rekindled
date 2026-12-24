package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.crucible.CrucibleBlockEntity;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.rotation.AxleRotation;
import gregtech.machine.rotation.TurbineMotion;
import gregtech.registry.GTElectric;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dynamos, motors and the like in the world. Their numbers are compared with the original in tests of their own. */
@ExtendWith(EphemeralTestServerProvider.class)
class ElectricMachinesTest {
    @Test
    void allOfThemExist(MinecraftServer server) {
        assertEquals(6 * 5 + 9, GTElectric.converters().count());
        assertEquals(5, GTElectric.engines().size());
        assertEquals(20, GTElectric.batteryBoxes().count());
        assertEquals(2, GTElectric.solarPanels().size());
        assertEquals(37, GTElectric.batteries().count());
        assertEquals(12, GTElectric.crystals().size());
        var dynamo = GTElectric.converters(ConverterKind.DYNAMO).getFirst().get().createProcess();
        assertEquals(32, dynamo.input().recommended());
        assertEquals(22, dynamo.output().recommended());
    }

    /** Back to back: the shaft of the motor turns the dynamo, whose current comes out in front. */
    @Test
    void motorsAndDynamosUndoEachOther(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var motor = site.machine(pos, "motor/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            site.build("axle/small/bronze", pos, Direction.EAST);
            var axle = (AxleBlockEntity) site.site().level.getBlockEntity(pos.east());
            var dynamo = site.machine(pos.east(2), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            assertEquals(InteractionResult.SUCCESS, site.use(GTTools.WRENCH.get(), pos.east(), Direction.EAST));
            assertTrue(site.isConnected(pos.east(), Direction.EAST), "An axle goes into the back of a dynamo");
            var heater = site.machine(pos.east(3), "heater/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);

            long arrived = 0;
            for (int tick = 0; tick < 100; tick++) {
                assertEquals(1, site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 64, 1));
                site.tick(motor, axle, dynamo);
                arrived += heater.process().energy();
                heater.process().clear();
            }
            // 64 EU become 32 RU, and those become 22 EU.
            assertTrue(arrived > 22 * 90 && arrived <= 22 * 100, arrived + " EU");
            assertEquals(TurbineMotion.CLOCKWISE_FAST, site.state(pos).getValue(ElectricMotorBlock.MOTION));
            AxleRotation before = site.state(pos.east()).getValue(AxleBlock.ROTATION);

            assertEquals(InteractionResult.SUCCESS, site.use(GTTools.MONKEY_WRENCH.get(), pos, Direction.UP));
            assertEquals(List.of("Counterclockwise"), site.messages());
            for (int tick = 0; tick < 20; tick++) {
                site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 1);
                site.tick(motor, axle, dynamo);
            }
            assertEquals(TurbineMotion.COUNTERCLOCKWISE_SLOW, site.state(pos).getValue(ElectricMotorBlock.MOTION));
            assertFalse(before == site.state(pos.east()).getValue(AxleBlock.ROTATION));
        });
    }

    @Test
    void wiresKnowWhereTheyCanBeAttached(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            // Each machine faces east. The wire is on the side that is named, and closed at first.
            assertTerminals(site, "dynamo/electric/lv", List.of(Direction.EAST));
            assertTerminals(site, "motor/electric/lv", List.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST));
            assertTerminals(site, "heater/electric/lv", List.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST));
            assertTerminals(site, "magnet/electric/lv", List.of(Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH));
            assertTerminals(site, "engine/electric/lv", List.of(Direction.WEST));
            assertTerminals(site, "transformer/electric/ulv_lv", List.of(Direction.values()));
            assertTerminals(site, "battery_box/lv", List.of(Direction.values()));
            assertNull(site.receiver(pos, Direction.EAST), "Current only comes out there");
        });
    }

    private static void assertTerminals(ElectricSite site, String id, List<Direction> expected) {
        BlockPos pos = site.center();
        site.machine(pos, id, Direction.EAST, BlockEntity.class);
        for (Direction side : Direction.values()) {
            BlockPos wire = pos.relative(side);
            site.wire(wire, "wire_gt01/tin");
            site.use(GTTools.WIRE_CUTTER.get(), wire, side.getOpposite());
            assertEquals(expected.contains(side), site.isConnected(wire, side.getOpposite()), id + " " + side);
        }
    }

    @Test
    void aTransformerWorksBothWays(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var transformer = site.machine(pos, "transformer/electric/lv_mv", Direction.EAST, ElectricConverterBlockEntity.class);
            var low = site.machine(pos.west(), "motor/electric/lv", Direction.WEST, ElectricConverterBlockEntity.class);
            var alsoLow = site.machine(pos.above(), "motor/electric/lv", Direction.UP, ElectricConverterBlockEntity.class);
            var high = site.machine(pos.east(), "motor/electric/mv", Direction.EAST, ElectricConverterBlockEntity.class);
            assertNull(site.receiver(pos, Direction.WEST));
            assertEquals(1, site.insert(pos, Direction.EAST, EnergyType.ELECTRICITY, 128, 1));
            site.tick(transformer);
            // Upwards comes before the west, and each has room for two.
            assertEquals(64, alsoLow.process().energy());
            assertEquals(64, low.process().energy());
            assertEquals(0, transformer.process().energy());

            // Nobody has room, so it keeps what it has and takes no more.
            assertEquals(1, site.insert(pos, Direction.EAST, EnergyType.ELECTRICITY, 128, 1));
            site.tick(transformer);
            assertEquals(128, transformer.process().energy());
            assertEquals(0, site.insert(pos, Direction.EAST, EnergyType.ELECTRICITY, 128, 1));
            low.process().clear();
            site.tick(transformer);
            assertEquals(64, transformer.process().energy());
            assertEquals(1, site.insert(pos, Direction.EAST, EnergyType.ELECTRICITY, 128, 1));

            site.use(GTTools.MONKEY_WRENCH.get(), pos, Direction.UP);
            assertEquals(List.of("Reversed"), site.messages());
            assertNull(site.receiver(pos, Direction.EAST));
            assertEquals(4, site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 4));
            high.process().clear();
            site.tick(transformer);
            assertEquals(128, high.process().energy());
            assertEquals(Activity.SOMETIMES, site.state(pos).getValue(ElectricTransformerBlock.ACTIVITY));

            var loaded = new ElectricConverterBlockEntity(pos, transformer.getBlockState());
            loaded.loadWithComponents(transformer.saveWithoutMetadata(server.registryAccess()), server.registryAccess());
            assertTrue(loaded.process().isReversed());
        });
    }

    @Test
    void aHeaterHeatsAnOvenAndBurns(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var heater = site.machine(pos, "heater/electric/mv", Direction.UP, ElectricConverterBlockEntity.class);
            var oven = site.site().place(pos.above(), "oven/steel", BasicMachineBlockEntity.class);
            Pig pig = EntityType.PIG.create(site.site().level);
            pig.setPos(Vec3.atCenterOf(pos));
            site.state(pos).entityInside(site.site().level, pos, pig);
            assertEquals(pig.getMaxHealth(), pig.getHealth(), "It is still cold");

            site.insert(pos, Direction.NORTH, EnergyType.ELECTRICITY, 128, 1);
            site.tick(heater);
            assertTrue(oven.process().state().storedEnergy() > 0);
            site.state(pos).entityInside(site.site().level, pos, pig);
            assertEquals(6.4F, pig.getMaxHealth() - pig.getHealth(), 0.01F);
            assertEquals(14 / 16.0, site.state(pos).getCollisionShape(site.site().level, pos).max(Direction.Axis.Y));
        });
    }

    @Test
    void anEngineStrikesAsHardAsItIsSet(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var engine = site.machine(pos, "engine/electric/lv", Direction.EAST, ElectricEngineBlockEntity.class);
            var crucible = site.site().place(pos.east(), "crucible/ceramic", CrucibleBlockEntity.class);
            assertNull(site.receiver(pos, Direction.UP));
            assertNotNull(site.receiver(pos, Direction.WEST));
            site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 1);
            site.tick(engine);
            assertTrue(crucible.process().contents().materials().stream().anyMatch(material -> material.name().equals("Air")));

            List<ItemStack> usual = drops(site, pos, engine);
            assertNull(usual.getFirst().get(DataComponents.BLOCK_STATE), "It stacks with new ones");
            site.use(GTTools.SCREWDRIVER.get(), pos, Direction.UP);
            assertEquals(List.of("Input: 34", "Output: 17"), site.messages());
            assertEquals(16, drops(site, pos, engine).getFirst().getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                    .get(ElectricEngineBlock.SETTING));
            for (int i = 0; i < 16; i++) site.use(GTTools.SCREWDRIVER.get(), pos, Direction.UP);
            assertEquals(List.of("Input: 2", "Output: 1"), site.messages());
        });
    }

    private static List<ItemStack> drops(ElectricSite site, BlockPos pos, BlockEntity machine) {
        return Block.getDrops(site.state(pos), site.site().level, pos, machine);
    }

    @Test
    void coldAndHeatComeOutOfACooler(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var cooler = site.machine(pos, "cooler/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            var oven = site.site().place(pos.west(), "oven/steel", BasicMachineBlockEntity.class);
            // Ovens only take heat from below.
            assertEquals(0, oven.process().state().storedEnergy());
            assertEquals(1, site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 1));
            assertNull(site.receiver(pos, Direction.WEST));
            var crucible = site.site().place(pos.west(), "crucible/ceramic", CrucibleBlockEntity.class);
            long before = crucible.process().temperature();
            for (int tick = 0; tick < 200; tick++) {
                site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 1);
                site.tick(cooler, crucible);
            }
            assertTrue(crucible.process().temperature() > before);
            assertTrue(site.state(pos).getValue(PlainConverterBlock.ACTIVE));
        });
    }

    @Test
    void solarPanelsWorkInDaylight(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var level = site.site().level;
            site.build("solar_panel/germanium", place(site, pos.below(), "motor/electric/lv"), Direction.UP);
            var panel = (SolarPanelBlockEntity) level.getBlockEntity(pos);
            var motor = (ElectricConverterBlockEntity) level.getBlockEntity(pos.below());
            level.setDayTime(6_000);
            level.updateSkyBrightness();
            level.setWeatherParameters(1_000, 0, false, false);
            site.tick(panel);
            assertEquals(16, motor.process().energy());
            assertTrue(site.state(pos).getValue(SolarPanelBlock.ACTIVE));
            level.setDayTime(18_000);
            level.updateSkyBrightness();
            motor.process().clear();
            site.tick(panel);
            assertEquals(0, motor.process().energy(), "The 2 EU of a night are too weak for it");
            assertTrue(site.state(pos).getValue(SolarPanelBlock.ACTIVE));

            // Something on top of it, even if it is another panel.
            level.setDayTime(6_000);
            level.updateSkyBrightness();
            level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            letLightFollow(level, () -> !level.canSeeSky(pos.above()));
            site.tick(panel);
            assertEquals(0, motor.process().energy());
            assertFalse(site.state(pos).getValue(SolarPanelBlock.ACTIVE));
        });
    }

    /** The game works out light on another thread between its ticks. */
    private static void letLightFollow(ServerLevel level, BooleanSupplier isDone) {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (!isDone.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "It does not get dark");
            level.getChunkSource().getLightEngine().tryScheduleUpdate();
            level.getServer().pollTask();
            Thread.onSpinWait();
        }
    }

    private static BlockPos place(ElectricSite site, BlockPos pos, String id) {
        site.machine(pos, id, Direction.DOWN, BlockEntity.class);
        return pos;
    }

    @Test
    void batteriesKeepTheirCharge(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var level = site.site().level;
            BatteryItem item = battery("battery/lead_acid/lv");
            ItemStack battery = item.withEnergy(32_000);
            assertEquals(1, battery.getMaxStackSize());
            assertEquals(16, new ItemStack(item).getMaxStackSize());
            assertEquals(4, item.charge(battery));

            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            var player = site.player(battery.copy());
            Vec3 top = new Vec3(0.5, 1, 0.5);
            assertFalse(ElectricSite.use(player, pos.below(), Direction.UP, top).consumesAction(), "Only those who sneak put it down");
            player.setShiftKeyDown(true);
            assertTrue(ElectricSite.use(player, pos.below(), Direction.UP, top).consumesAction());
            assertEquals(4, site.state(pos).getValue(BatteryBlock.CHARGE));
            site.use(GTTools.MAGNIFYING_GLASS.get(), pos, Direction.UP);
            assertEquals(List.of("32,000 of 64,000 EU"), site.messages());
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> level.destroyBlock(pos, true));
            assertTrue(ItemStack.matches(battery, dropped.getFirst().getItem()));
        });
    }

    @Test
    void aBatteryBoxStoresAndGives(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var box = site.machine(pos, "battery_box/lv", Direction.EAST, BatteryBoxBlockEntity.class);
            var motor = site.machine(pos.east(), "motor/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            site.tick(box);
            assertEquals(0, site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 4), "Without batteries it is of no use");

            BatteryItem item = battery("battery/alkaline/lv");
            var hopper = box.automationAccess(Direction.UP);
            assertEquals(1, hopper.insertItem(0, new ItemStack(GTTools.WRENCH.get()), false).getCount(), "Only batteries");
            assertEquals(1, hopper.insertItem(0, new ItemStack(battery("battery/red_energium_crystal/t1")), false).getCount(), "Not for light");
            assertEquals(1, hopper.insertItem(0, new ItemStack(item, 2), false).getCount(), "One in each slot");
            assertTrue(hopper.insertItem(1, new ItemStack(item), false).isEmpty());

            site.insert(pos.east(), Direction.UP, EnergyType.ELECTRICITY, 64, 1);
            for (int tick = 0; tick < 2_000; tick++) {
                site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 16);
                site.tick(box);
            }
            assertTrue(item.stored(box.inventory().getStackInSlot(0)) > 50_000, item.stored(box.inventory().getStackInSlot(0)) + " EU");
            assertEquals(item.stored(box.inventory().getStackInSlot(0)), item.stored(box.inventory().getStackInSlot(1)));
            assertTrue(site.state(pos).getValue(BatteryBoxBlock.ACTIVITY) != Activity.NONE);

            // Two batteries give two amperes, until nothing is left.
            long given = 0;
            int ticks = 0;
            long inside = box.process().energy() + 2 * item.stored(box.inventory().getStackInSlot(0));
            for (; ticks < 20_000 && box.process().energy() >= 32; ticks++) {
                motor.process().clear();
                site.tick(box);
                given += motor.process().energy();
                assertTrue(motor.process().energy() <= 64);
            }
            assertTrue(inside - given < 100, "Nothing is lost: " + inside + " EU became " + given);
            assertEquals(ItemStack.EMPTY, box.inventory().getStackInSlot(2));

            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.site().level.removeBlock(pos, false));
            assertEquals(2, dropped.stream().filter(entity -> entity.getItem().is(item)).count());
        });
    }

    @Test
    void theScreenHasASlotForEveryBattery(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var player = site.player(ItemStack.EMPTY);
            for (int slots : new int[] {4, 16}) {
                var box = site.machine(site.center(), slots == 4 ? "battery_box/hv" : "large_battery_box/hv", Direction.EAST, BatteryBoxBlockEntity.class);
                BatteryBoxMenu menu = new BatteryBoxMenu(1, player.getInventory(), box);
                assertEquals(slots + 36, menu.slots.size());
                assertEquals(slots == 4 ? 71 : 53, menu.slots.getFirst().x);
                assertEquals(slots == 4 ? 26 : 8, menu.slots.getFirst().y);
                assertEquals(slots == 4 ? 89 : 107, menu.slots.get(slots - 1).x);
                assertEquals(slots == 4 ? 44 : 62, menu.slots.get(slots - 1).y);

                player.getInventory().setItem(9, new ItemStack(battery("battery/lead_acid/hv"), 3));
                // The game repeats this for as long as something is left.
                for (int i = 0; i < 3; i++) menu.quickMoveStack(player, slots + 9);
                assertEquals(1, box.inventory().getStackInSlot(0).getCount());
                assertEquals(1, box.inventory().getStackInSlot(2).getCount());
                assertTrue(player.getInventory().getItem(9).isEmpty());
                menu.quickMoveStack(player, 0);
                assertTrue(box.inventory().getStackInSlot(0).isEmpty());
                player.getInventory().clearContent();
            }
        });
    }

    private static BatteryItem battery(String id) {
        return GTElectric.batteries().filter(battery -> battery.getId().getPath().equals(id)).findFirst().orElseThrow().get();
    }
}
