package gregtech.machine.multiblock.power;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.machine.burningbox.SolidBurningBoxBlock;
import gregtech.machine.burningbox.SolidBurningBoxBlockEntity;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.multiblock.process.FluidFuel;
import gregtech.machine.multiblock.process.ProcessTank;
import gregtech.machine.rotation.AxleBlock;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.recipe.FuelMap;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import gregtech.registry.LargePowerMachines;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolMaterials;
import gregtech.wire.WireBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Large boilers, turbines, dynamos and heat exchangers at work, tick by tick, on their own and with each other. */
@ExtendWith(EphemeralTestServerProvider.class)
class LargePowerMachinesTest {
    private static final int EXCHANGER = 17197;
    private static final int BOILER = 17201;
    private static final int BIG_BOILER = 17203;
    private static final int STEAM_TURBINE = 17211;
    private static final int DYNAMO = 17221;
    private static final int GAS_TURBINE = 17231;

    /** What a boiler of stainless steel gives per tick. It holds 10,000 times as much. */
    private static final long STEAM = 8_192;
    private static final long CAPACITY = STEAM * 10_000;
    private static final int STAINLESS_WALL = 18022;
    private static final int TRANSMITTER = 18101;

    private static LargeBoilerBlockEntity boiler(MultiblockSite site, BlockPos pos) {
        return site.build(BOILER, pos, Direction.NORTH, LargeBoilerBlockEntity.class);
    }

    @Test
    void thereAreAllOfThem(MinecraftServer server) {
        assertEquals(5, LargePowerMachines.boilers().size());
        assertEquals(4, LargePowerMachines.steamTurbines().size());
        assertEquals(4, LargePowerMachines.gasTurbines().size());
        assertEquals(4, LargePowerMachines.dynamos().size());
        assertEquals("multiblock/boiler/stainless_steel", LargePowerMachines.boilers().getFirst().getId().getPath());
        assertEquals("multiblock/gas_turbine/vibramantium", LargePowerMachines.gasTurbines().getLast().getId().getPath());
        assertEquals("multiblock/large_heat_exchanger", LargePowerMachines.heatExchanger().getId().getPath());
    }

    @Test
    void fuelsAreFoundHoweverLittleThereIs(MinecraftServer server) {
        FluidFuel<Fluid> butane = FluidFuels.GAS.find(GTFluids.get("butane"));
        assertEquals(7, butane.litres());
        assertEquals(64 * 56, butane.energy());
        assertEquals(List.of(GTFluids.get("water"), GTFluids.get("carbondioxide")), butane.exhaust().stream().map(amount -> amount.fluid()).toList());
        assertEquals(List.of(7L, 6L), butane.exhaust().stream().map(amount -> amount.amount()).toList());
        assertEquals(80, FluidFuels.HOT.find(Fluids.LAVA).energy());
        assertNull(FluidFuels.GAS.find(Fluids.LAVA));
        assertNull(FluidFuels.HOT.find(GTFluids.get("butane")));
        for (FuelMap.Fuel fuel : FuelMap.GAS.fuels()) assertEquals(fuel.energy(), FluidFuels.GAS.find(fuel.input().getFluid()).energy());
        for (FuelMap.Fuel fuel : FuelMap.HOT.fuels()) assertEquals(fuel.energy(), FluidFuels.HOT.find(fuel.input().getFluid()).energy());
    }

    /** Eight burning boxes give exactly what the boiler is made for. The ninth would be without air. */
    @Test
    void coalMakesElectricity(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            ElectricSite electric = new ElectricSite(site.site(), new ArrayList<>());
            BlockPos center = site.center().east(5);
            var boiler = boiler(site, center.north());
            List<SolidBurningBoxBlockEntity> boxes = boxesBelow(site, center.below(2));
            var turbine = site.build(STEAM_TURBINE, center.above().west(2), Direction.EAST, LargeSteamTurbineBlockEntity.class);
            var dynamo = site.build(DYNAMO, center.above().west(6), Direction.EAST, LargeDynamoBlockEntity.class);
            var box = batteryBox(electric, center.above().west(11), "ev");
            BlockPos wirePos = center.above().west(10);
            electric.build("cable_gt01/tungsten", dynamo.getBlockPos().west(3), Direction.WEST);
            assertTrue(electric.isConnected(wirePos, Direction.EAST), "It connects to the dynamo by itself");
            electric.use(GTTools.WIRE_CUTTER.get(), wirePos, Direction.WEST);
            assertTrue(electric.isConnected(wirePos, Direction.WEST));
            WireBlockEntity wire = electric.load(wirePos);
            for (var machine : List.of(boiler, turbine, dynamo)) assertTrue(machine.formation().isFormed(), machine.toString());

            List<BlockEntity> all = new ArrayList<>(boxes);
            all.addAll(List.of(boiler, turbine, dynamo, box));
            BlockEntity[] machines = all.toArray(BlockEntity[]::new);
            int ticks = 0;
            while (box.process().energy() == 0) {
                assertTrue(ticks++ < 5_200, "No electricity, but " + boiler.process().process().steam() + " L of steam");
                feed(site, boxes, boiler, ticks);
                electric.tick(machines);
            }
            assertTrue(ticks > 5_000, "Half of the boiler has to be full: " + ticks);
            assertEquals(16, site.state(boiler.getBlockPos()).getValue(LargeBoilerBlock.PRESSURE));

            // 8192 L of steam are 2730 RU, and these are 2047 EU.
            long before = box.process().energy();
            for (int tick = 0; tick < 100; tick++) {
                feed(site, boxes, boiler, ++ticks);
                electric.tick(machines);
            }
            long perTick = (box.process().energy() - before) / 100;
            assertTrue(perTick > 1_950 && perTick <= 2_047, "Only " + perTick + " EU per tick");
            assertTrue(wire.powerLastTick() > 0);
            assertTrue(turbine.getBlockState().getValue(LargeConverterBlock.ACTIVE));
            assertTrue(turbine.getBlockState().getValue(LargeTurbineBlock.FORMED));
            assertTrue(dynamo.getBlockState().getValue(LargeConverterBlock.ACTIVE));
            // Used steam waits as distilled water in the lowest layer.
            BlockPos bottom = turbine.getBlockPos().below().west(2);
            assertTrue(turbine.process().water() > 4_000);
            assertEquals("ic2distilledwater", nameOf(site.fluids(bottom, Direction.DOWN).drain(1_000, FluidAction.EXECUTE)));
            assertNull(site.fluids(bottom.above(), Direction.DOWN));

            // Nothing comes out without a part of the turbine, and then nothing without one of the dynamo.
            for (var broken : List.of(turbine, dynamo)) {
                BlockPos missing = broken.getBlockPos().west(3).above();
                BlockState part = site.state(missing);
                site.level().removeBlock(missing, false);
                electric.tick(machines);
                electric.tick(machines);
                long rest = box.process().energy();
                for (int tick = 0; tick < 20; tick++) electric.tick(machines);
                assertEquals(rest, box.process().energy(), "Without " + missing);
                site.level().setBlockAndUpdate(missing, part);
                for (int tick = 0; tick < 20; tick++) electric.tick(machines);
                assertTrue(box.process().energy() > rest, "With " + missing);
            }
        });
    }

    /** One without batteries takes nothing. */
    private static BatteryBoxBlockEntity batteryBox(ElectricSite site, BlockPos pos, String tier) {
        var box = site.machine(pos, "battery_box/" + tier, Direction.WEST, BatteryBoxBlockEntity.class);
        ItemStack battery = GTElectric.batteries().filter(item -> item.getId().getPath().endsWith("/" + tier)).findFirst().orElseThrow().toStack();
        for (int slot = 0; slot < box.inventory().getSlots(); slot++) box.inventory().setStackInSlot(slot, battery.copy());
        return box;
    }

    private static List<SolidBurningBoxBlockEntity> boxesBelow(MultiblockSite site, BlockPos center) {
        List<SolidBurningBoxBlockEntity> boxes = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (BlockPos pos : List.of(center.relative(side), center.relative(side).relative(side.getClockWise()))) {
                var box = site.site().place(pos, "burning_box/solid_dense/tungsten", SolidBurningBoxBlockEntity.class);
                site.level().setBlockAndUpdate(pos, site.state(pos)
                        .setValue(SolidBurningBoxBlock.FACING, side).setValue(SolidBurningBoxBlock.LIT, true));
                box.inventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
                boxes.add(box);
            }
        }
        return boxes;
    }

    private static void feed(MultiblockSite site, List<SolidBurningBoxBlockEntity> boxes, LargeBoilerBlockEntity boiler, int tick) {
        if (tick % 100 != 1) return;
        for (SolidBurningBoxBlockEntity box : boxes) {
            box.inventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
            box.inventory().setStackInSlot(1, ItemStack.EMPTY);
        }
        site.fill(boiler.getBlockPos().south().east(), Direction.EAST, "ic2distilledwater", 128_000);
    }

    /** All of its heat goes into a boiler that stands on it, which is exactly made for it. */
    @Test
    void lavaHeatsABoiler(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center();
            var exchanger = site.build(EXCHANGER, pos, Direction.DOWN, LargeHeatExchangerBlockEntity.class);
            var boiler = site.build(BIG_BOILER, pos.above(3).north(), Direction.NORTH, LargeBoilerBlockEntity.class);
            assertTrue(exchanger.formation().isFormed() && boiler.formation().isFormed());
            var drum = site.site().place(pos.below(), "drum/stainless_steel", BarrelBlockEntity.class);

            assertEquals(0, site.fill(pos.east(), Direction.EAST, "water", 100));
            assertEquals(0, site.fill(pos, Direction.EAST, "butane", 100));
            assertEquals(163_840, site.fill(pos.east(), Direction.EAST, "lava", 200_000));
            assertNull(site.fluids(pos.above(), Direction.UP), "Only the lower layer takes something");
            assertEquals(2, site.fluids(pos, Direction.NORTH).getTanks());

            site.site().tick(1, exchanger);
            // For two ticks in advance, 80 HU for each litre.
            assertEquals(410, 163_840 - exchanger.process().hotTank().amount());
            assertEquals(410, site.fluids(pos.below(), Direction.UP).getFluidInTank(0).getAmount());
            for (int tick = 1; tick <= 50; tick++) {
                site.site().tick(1, exchanger);
                assertEquals(16_384L * tick, boiler.process().process().heat(), "In tick " + tick);
            }

            // It goes on without a part, as in the original, but pipes at the others have to wait.
            BlockPos part = pos.east();
            BlockState wall = site.state(part);
            site.level().removeBlock(part, false);
            site.site().tick(1, exchanger);
            assertEquals(16_384L * 51, boiler.process().process().heat());
            assertNull(site.fluids(pos.west(), Direction.WEST));
            site.level().setBlockAndUpdate(part, wall);
            assertTrue(exchanger.formation().isFormed());
            assertTrue(site.fill(pos.west(), Direction.WEST, "lava", 1_000) > 0);

            // What cannot leave stops it.
            site.level().removeBlock(drum.getBlockPos(), false);
            for (int tick = 0; tick < 2_000; tick++) {
                site.fill(pos.west(), Direction.WEST, "lava", 1_000);
                site.site().tick(1, exchanger);
            }
            assertTrue(exchanger.process().coldTank().amount() >= 16_384 * 20);
            assertEquals(0, exchanger.process().energy());
            assertEquals("ic2pahoehoelava", nameOf(site.fluids(pos, Direction.DOWN).drain(1_000, FluidAction.EXECUTE)));

            long cold = exchanger.process().coldTank().amount();
            long hot = exchanger.process().hotTank().amount();
            var loaded = (LargeHeatExchangerBlockEntity) site.reload(pos);
            assertEquals(cold, loaded.process().coldTank().amount());
            assertEquals(hot, loaded.process().hotTank().amount());
            assertEquals(Fluids.LAVA, loaded.process().hotTank().fluid());
        });
    }

    @Test
    void gasTurnsAnAxle(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            ElectricSite electric = new ElectricSite(site.site(), new ArrayList<>());
            BlockPos pos = site.center().east(4);
            var turbine = site.build(GAS_TURBINE, pos, Direction.EAST, LargeGasTurbineBlockEntity.class);
            electric.build("axle/huge/tungstensteel", pos.west(3), Direction.WEST);
            assertTrue(AxleBlock.isConnected(site.state(pos.west(4)), Direction.EAST), "It connects by itself");
            site.level().removeBlock(pos.west(4), false);
            var dynamo = site.build(DYNAMO, pos.west(4), Direction.EAST, LargeDynamoBlockEntity.class);
            // Nothing smaller stands this voltage, and there are no batteries for it.
            var heater = electric.machine(pos.west(8), "heater/electric/iv", Direction.UP, ElectricConverterBlockEntity.class);

            assertEquals(0, site.fill(pos, Direction.EAST, "steam", 100));
            assertEquals(0, site.fill(pos.west(), Direction.EAST, "methane", 100), "Only the front takes gas");
            assertEquals(12_288 * 4, site.fill(pos.above().north(), Direction.EAST, "methane", 100_000));
            site.site().tick(1, turbine, dynamo);
            // It burns for twice the recommended heat: 12288 / (64 * 30) are 7 times 5 L.
            assertEquals(12_288 * 4 - 35, turbine.process().fuelTank().amount());
            assertEquals(List.of(42L, 21L, 0L), turbine.process().exhaustTanks().stream().map(ProcessTank::amount).toList());
            // So it turns twice as fast as recommended, and so does the dynamo.
            assertEquals(0, dynamo.process().energy());
            assertTrue(dynamo.process().isActive());
            assertEquals(6_144, heater.process().energy());

            BlockPos bottom = pos.below().west(3);
            assertEquals(0, site.fill(bottom, Direction.WEST, "methane", 100));
            assertEquals(20, site.fluids(bottom, Direction.WEST).drain(MultiblockSite.fluid("carbondioxide", 20), FluidAction.EXECUTE).getAmount());
            assertTrue(site.fluids(bottom, Direction.WEST).drain(MultiblockSite.fluid("methane", 20), FluidAction.EXECUTE).isEmpty());
            assertFalse(site.fluids(bottom, Direction.WEST).drain(5, FluidAction.EXECUTE).isEmpty());

            // Without a part nothing burns, and it goes on when that is back.
            BlockPos missing = pos.above().west();
            site.level().removeBlock(missing, false);
            long fuel = turbine.process().fuelTank().amount();
            site.site().tick(10, turbine, dynamo);
            assertEquals(fuel, turbine.process().fuelTank().amount());
            assertFalse(turbine.getBlockState().getValue(LargeTurbineBlock.FORMED));
            assertFalse(dynamo.process().isActive());
            site.put(missing, STAINLESS_WALL);
            site.site().tick(10, turbine, dynamo);
            assertTrue(turbine.process().fuelTank().amount() < fuel);
            assertTrue(turbine.getBlockState().getValue(LargeTurbineBlock.FORMED));
            assertTrue(dynamo.process().isActive());

            var loaded = (LargeGasTurbineBlockEntity) site.reload(pos);
            assertEquals(turbine.process().fuelTank().amount(), loaded.process().fuelTank().amount());
            assertEquals(GTFluids.get("methane"), loaded.process().fuelTank().fluid());
            assertEquals(turbine.process().exhaustTanks().get(1).amount(), loaded.process().exhaustTanks().get(1).amount());
            assertEquals(turbine.process().energy(), loaded.process().energy());

            // Switched off, it takes nothing.
            loaded.setStopped(true);
            assertEquals(0, site.fill(pos, Direction.EAST, "methane", 100));
            assertTrue(((LargeGasTurbineBlockEntity) site.reload(pos)).isStopped());
        });
    }

    /** A turbine and a dynamo in a row, in every direction. Up and down as well. */
    @Test
    void theyPointInAllDirections(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (Direction front : Direction.values()) {
                site.clear();
                BlockPos pos = site.center().relative(front, 3);
                var turbine = site.build(STEAM_TURBINE, pos, front, LargeSteamTurbineBlockEntity.class);
                var dynamo = site.build(DYNAMO, pos.relative(front, -4), front, LargeDynamoBlockEntity.class);
                assertTrue(turbine.formation().isFormed() && dynamo.formation().isFormed(), front.toString());
                assertEquals(12_288 * 2, site.fill(pos, front, "steam", 12_288 * 2));
                site.site().tick(1, turbine);
                assertEquals(4_096, dynamo.process().energy(), front.toString());
                BlockPos end = pos.relative(front, -7);
                EnergyReceiver outlet = site.energy(end, front.getOpposite());
                assertTrue(outlet.takes(EnergyType.ELECTRICITY));
                assertFalse(outlet.takes(EnergyType.ROTATION));
                assertEquals(0, outlet.insert(EnergyType.ELECTRICITY, 2_048, 1, false));
                for (Direction side : Direction.values()) {
                    if (side != front.getOpposite()) assertFalse(site.energy(end, side).takes(EnergyType.ELECTRICITY), side.toString());
                    assertEquals(side == front, site.energy(dynamo.getBlockPos(), side) != null, side.toString());
                }
                site.site().tick(1, dynamo);
                assertTrue(dynamo.process().isActive());
                assertEquals(front != Direction.DOWN && front != Direction.UP, turbine.getBlockPos().getY() == dynamo.getBlockPos().getY());

                var loaded = (LargeSteamTurbineBlockEntity) site.reload(pos);
                assertEquals(turbine.process().state(), loaded.process().state());
            }
        });
    }

    @Test
    void steamLeavesThroughAllHolesAndPipesCanPullIt(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                site.clear();
                BlockPos center = site.center();
                var boiler = site.build(BOILER, center.relative(front), front, LargeBoilerBlockEntity.class);
                List<BlockPos> holes = List.of(center.above(3), center.above().west(2), center.above().east(2), center.above().north(2), center.above().south(2));
                holes.forEach(hole -> site.site().place(hole, "drum/stainless_steel", BarrelBlockEntity.class));
                boiler.process().load(0, CAPACITY / 2 + 5_000, 10_000);
                site.site().tick(1, boiler);
                for (BlockPos hole : holes) assertEquals(1_000, site.fluids(hole, Direction.UP).getFluidInTank(0).getAmount(), front + " " + hole);
                assertEquals(CAPACITY / 2, boiler.process().process().steam());

                BlockPos upper = center.above(2).east().north();
                assertEquals(100, site.fluids(upper, Direction.UP).drain(100, FluidAction.EXECUTE).getAmount());
                assertEquals(0, site.fill(upper, Direction.UP, "water", 100));
                IFluidHandler lower = site.fluids(center.relative(front.getOpposite()), front.getOpposite());
                assertTrue(lower.drain(100, FluidAction.EXECUTE).isEmpty());
                assertEquals(100, lower.fill(MultiblockSite.fluid("water", 100), FluidAction.EXECUTE));
                assertEquals(CAPACITY / 2 - 100, boiler.process().process().steam());
                // The main block does both.
                assertEquals(100, site.fill(boiler.getBlockPos(), front, "water", 100));
                assertEquals(100, site.fluids(boiler.getBlockPos(), front).drain(100, FluidAction.EXECUTE).getAmount());
                assertEquals(4, site.energy(center.below(), Direction.DOWN).insert(EnergyType.HEAT, 10, 4, false));
                assertNull(site.energy(upper, Direction.UP));
                assertEquals(40, boiler.process().process().heat());

                boiler.setChanged();
                var loaded = (LargeBoilerBlockEntity) site.reload(boiler.getBlockPos());
                assertEquals(200, loaded.water().getAmount());
                assertEquals(CAPACITY / 2 - 200, loaded.process().process().steam());
                assertEquals(40, loaded.process().process().heat());
            }
        });
    }

    @Test
    void aBoilerThatBreaksUnderPressureBursts(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center().north();
            BlockPos part = site.center().above(2).south();
            var boiler = boiler(site, pos);
            // The gauge shows 4, which is not dangerous yet.
            boiler.process().load(0, CAPACITY / 10, 10_000);
            site.site().tick(1, boiler);
            assertEquals(4, site.state(pos).getValue(LargeBoilerBlock.PRESSURE));
            site.level().removeBlock(part, false);
            site.site().tick(10, boiler);
            assertFalse(boiler.isRemoved());
            // It goes on boiling without its wall, but pipes have to wait.
            assertNull(site.fluids(site.center().east(), Direction.EAST));
            site.put(part, STAINLESS_WALL);
            site.site().tick(1, boiler);
            assertTrue(boiler.formation().isFormed());
            assertNotNull(site.fluids(site.center().east(), Direction.EAST));

            boiler.process().load(0, CAPACITY / 4, 10_000);
            site.site().tick(5, boiler);
            assertFalse(boiler.isRemoved());
            site.level().setBlockAndUpdate(pos.north(), Blocks.WHITE_WOOL.defaultBlockState());
            site.level().removeBlock(part, false);
            site.site().tick(1, boiler);
            assertTrue(boiler.isRemoved());
            assertTrue(site.state(pos).isAir());
            assertTrue(site.state(pos.north()).isAir(), "It explodes with a strength of 6.5");

            // Too much of anything is enough, even if it is complete.
            for (long[] contents : new long[][] {{CAPACITY + 1, 0}, {0, CAPACITY}}) {
                site.clear();
                boiler = boiler(site, pos);
                boiler.process().load(contents[0], contents[1], 10_000);
                site.site().tick(1, boiler);
                assertTrue(boiler.isRemoved());
            }
        });
    }

    @Test
    void toolsTellAndClean(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            BlockPos pos = site.center().north();
            var boiler = boiler(site, pos);
            BlockPos part = site.center().above().east();
            boiler.process().load(800, 1_000, 7_500);
            assertEquals(List.of(text("boiler.heat", 800, CAPACITY)), use(site, new ItemStack(GTTools.THERMOMETER.get()), part, Direction.NORTH));
            assertEquals(List.of(text("boiler.limescale", "25.00"), text("boiler.no_water")), use(site, GTTools.MAGNIFYING_GLASS.get(), part));
            assertEquals(List.of(), use(site, GTTools.CHISEL.get(), part));
            assertEquals(10_000, boiler.process().process().efficiency());
            assertEquals(0, boiler.process().process().steam());
            assertEquals(text("boiler.no_limescale"), use(site, GTTools.MAGNIFYING_GLASS.get(), pos).getFirst());
            site.put(site.center().below(), STAINLESS_WALL);
            assertEquals(List.of(text("multiblock.not_formed")), use(site, GTTools.MAGNIFYING_GLASS.get(), pos));
            site.put(site.center().below(), TRANSMITTER);
            assertEquals(text("boiler.no_limescale"), use(site, GTTools.MAGNIFYING_GLASS.get(), pos).getFirst());

            // Somebody who opens it under pressure.
            boiler.process().load(0, CAPACITY / 2 + 1, 7_500);
            use(site, GTTools.CHISEL.get(), pos);
            assertTrue(boiler.isRemoved());

            site.clear();
            var exchanger = site.build(EXCHANGER, site.center(), Direction.DOWN, LargeHeatExchangerBlockEntity.class);
            List<String> told = use(site, GTTools.MAGNIFYING_GLASS.get(), site.center().above());
            assertEquals(3, told.size(), told.toString());
            assertEquals(text("multiblock.formed"), told.getFirst());
            use(site, GTTools.WRENCH.get(), site.center());
            assertEquals(Direction.DOWN, exchanger.getBlockState().getValue(LargeHeatExchangerBlock.FACING));

            site.clear();
            var turbine = site.build(STEAM_TURBINE, site.center(), Direction.NORTH, LargeSteamTurbineBlockEntity.class);
            assertEquals(List.of(text("multiblock.formed")), use(site, GTTools.MAGNIFYING_GLASS.get(), site.center()));
            // A wrench turns it, and then its parts are in the wrong places.
            use(site, steel(GTTools.WRENCH.get()), site.center(), Direction.UP);
            assertEquals(Direction.UP, turbine.getBlockState().getValue(LargeConverterBlock.FACING));
            site.site().tick(1, turbine);
            assertFalse(turbine.formation().isFormed());
        });
    }

    private static List<String> use(MultiblockSite site, MaterialToolItem tool, BlockPos pos) {
        return use(site, steel(tool), pos, Direction.NORTH);
    }

    private static List<String> use(MultiblockSite site, ItemStack tool, BlockPos pos, Direction side) {
        site.messages().clear();
        ElectricSite.use(site.player(tool), pos, side, new Vec3(0.5, 0.5, 0.5).relative(side, 0.5));
        return List.copyOf(site.messages());
    }

    private static ItemStack steel(MaterialToolItem tool) {
        return tool.create(ToolMaterials.of("Steel", "Steel"));
    }

    private static String text(String key, Object... values) {
        return Component.translatable("message.gregtech." + key, values).getString();
    }

    private static String nameOf(FluidStack fluid) {
        return GTFluids.definitionOf(fluid.getFluid()).orElseThrow().name();
    }
}
