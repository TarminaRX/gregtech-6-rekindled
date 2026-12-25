package gregtech.machine.fuel;

import gregtech.GregTech;
import gregtech.machine.TestSite;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.electric.BatteryItem;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.rotation.AxleBlockEntity;
import gregtech.machine.steam.SteamBoilerBlockEntity;
import gregtech.machine.tank.BarrelBlockEntity;
import gregtech.registry.GTBurners;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

/** Heat exchangers and diesel engines in the world. */
@ExtendWith(EphemeralTestServerProvider.class)
class FluidGeneratorsTest {
    /** A litre of lava is 80 HU, and one of diesel 448 RU. */
    private static final long LAVA = 80;
    private static final long DIESEL = 448;

    @Test
    void everyOneHasTheExportedValues(MinecraftServer server) {
        assertEquals(8, GTBurners.heatExchangers().size());
        assertEquals(8, GTBurners.dieselEngines().size());
        GTBurners.heatExchangers().forEach(block -> {
            var parameters = block.get().definition().parameters();
            assertEquals(parameters.getLong("gt.output"), block.get().createProcess().rate());
            assertEquals(parameters.getInt("gt.eff"), block.get().createProcess().efficiency());
            assertEquals("ENERGY.HEAT", parameters.getString("gt.energy.emitted"));
            assertEquals("gt.recipe.fuels.hot", parameters.getString("gt.fuelmap"));
        });
        GTBurners.dieselEngines().forEach(block -> {
            var parameters = block.get().definition().parameters();
            assertEquals(parameters.getLong("gt.output"), block.get().createProcess().rate());
            assertEquals("ENERGY.KINETIC_ROTATION", parameters.getString("gt.energy.emitted"));
            assertEquals("gt.recipe.fuels.engine", parameters.getString("gt.fuelmap"));
        });
    }

    /** Lava below a boiler, with a drum in front for what is left of it. */
    @Test
    void lavaBoilsWater(MinecraftServer server) {
        TestSite.on(server, site -> {
            var exchanger = site.place(site.center(), "heat_exchanger_dense/invar", HeatExchangerBlockEntity.class);
            var boiler = site.place(site.center().above(), "boiler/steam/lead", SteamBoilerBlockEntity.class);
            var drum = site.place(site.center().north(), "drum/stainless_steel", BarrelBlockEntity.class);
            boiler.fluidAccess(Direction.NORTH).fill(fluid("water", 4_000), FluidAction.EXECUTE);
            assertEquals(640, fill(site, site.center(), Direction.EAST, "lava", 1_000));
            assertEquals(0, fill(site, site.center(), Direction.EAST, "water", 1_000));
            int ticks = 0;
            while (!exchanger.process().input().isEmpty() || exchanger.process().energy() > 0) {
                site.tick(1, exchanger, boiler);
                assertTrue(ticks++ < 2_000);
            }
            // The first tick only gets the lava going.
            assertEquals(640 * LAVA / 64 + 1, ticks);
            assertEquals(640, tank(site, drum.getBlockPos(), Direction.UP).getFluidInTank(0).getAmount());
            assertTrue(tank(site, drum.getBlockPos(), Direction.UP).getFluidInTank(0).is(GTFluids.get("ic2pahoehoelava")));
            assertTrue(boiler.process().steam() > 0);
            assertTrue(exchanger.getBlockState().getValue(HeatExchangerBlock.ACTIVE));
            site.tick(64, exchanger);
            assertFalse(exchanger.getBlockState().getValue(HeatExchangerBlock.ACTIVE));
        });
    }

    @Test
    void anExchangerStopsWhenNobodyTakesTheColdLava(MinecraftServer server) {
        TestSite.on(server, site -> {
            var exchanger = site.place(site.center(), "heat_exchanger/invar", HeatExchangerBlockEntity.class);
            for (int i = 0; i < 5_000; i++) {
                fill(site, site.center(), Direction.EAST, "lava", 160);
                site.tick(1, exchanger);
            }
            assertEquals(16 * 20, exchanger.process().output().amount());
            assertEquals(0, exchanger.process().energy());
            assertFalse(exchanger.isWorking());
            // Pipes only get what is cold, taps both.
            IFluidHandler pipe = tank(site, site.center(), Direction.UP);
            assertTrue(pipe.drain(fluid("lava", 1_000), FluidAction.SIMULATE).isEmpty());
            assertEquals(320, pipe.drain(1_000, FluidAction.SIMULATE).getAmount());
            IFluidHandler tap = exchanger.fittingFluids(Direction.UP);
            assertEquals(320, tap.drain(1_000, FluidAction.EXECUTE).getAmount());
            assertTrue(tap.drain(1_000, FluidAction.EXECUTE).is(GTFluids.get("lava")));
        });
    }

    /** An engine, an axle, a dynamo and a battery box, one behind the other. All that gets lost is what gets the axle going. */
    @Test
    void dieselChargesBatteries(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center().west(2);
            var engine = site.machine(pos, "diesel_engine/steel", Direction.EAST, DieselEngineBlockEntity.class);
            var dynamo = site.machine(pos.east(2), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            site.build("axle/small/bronze", pos, Direction.EAST);
            site.use(GTTools.WRENCH.get(), pos.east(), Direction.EAST);
            var axle = (AxleBlockEntity) site.site().level.getBlockEntity(pos.east());
            var box = site.machine(pos.east(3), "battery_box/lv", Direction.UP, BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            for (int slot = 0; slot < 4; slot++) box.inventory().setStackInSlot(slot, new ItemStack(battery));

            assertEquals(50, fill(site.site(), pos, Direction.UP, "diesel", 50));
            int working = 0;
            // A new axle does not turn yet.
            site.tick(axle);
            for (int i = 0; i < 1_000; i++) {
                site.tick(engine, axle, dynamo, box);
                if (dynamo.process().isActive()) working++;
                if (i == 100) assertTrue(engine.getBlockState().getValue(DieselEngineBlock.ACTIVE));
            }
            assertEquals(50 * DIESEL / 32 - 1, working);
            long stored = box.process().energy();
            for (int slot = 0; slot < 4; slot++) stored += battery.stored(box.inventory().getStackInSlot(slot));
            // The dynamo makes 22 EU of 32 RU.
            assertEquals((50 * DIESEL / 32 - 1) * 22, stored);
            // The exhaust blew away behind it.
            assertTrue(engine.process().output().isEmpty());
            assertFalse(engine.getBlockState().getValue(DieselEngineBlock.ACTIVE));
        });
    }

    @Test
    void aBlockedExhaustChokesTheEngine(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var engine = site.machine(site.center(), "diesel_engine/bronze", Direction.EAST, DieselEngineBlockEntity.class);
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            for (int i = 0; i < 6_000; i++) {
                fill(site.site(), site.center(), Direction.UP, "diesel", 160);
                site.tick(engine);
            }
            assertEquals(160, engine.process().output().amount());
            assertFalse(engine.isWorking());
            assertFalse(engine.couldWork());
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.AIR.defaultBlockState());
            site.tick(engine, engine);
            assertTrue(engine.isWorking());

            // Something that takes the exhaust gets all of it.
            var drum = site.site().place(site.center().west(), "drum/stainless_steel", BarrelBlockEntity.class);
            for (int i = 0; i < 500; i++) site.tick(engine);
            assertTrue(tank(site.site(), drum.getBlockPos(), Direction.UP).getFluidInTank(0).is(GTFluids.get("carbondioxide")));
        });
    }

    @Test
    void anEngineCanBeSwitchedOff(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var engine = site.machine(site.center(), "diesel_engine/bronze", Direction.EAST, DieselEngineBlockEntity.class);
            engine.switchOn(false);
            assertEquals(10, fill(site.site(), site.center(), Direction.UP, "diesel", 10));
            for (int i = 0; i < 100; i++) site.tick(engine);
            assertEquals(10, engine.process().input().amount());
            engine.switchOn(true);
            site.tick(engine);
            assertEquals(9, engine.process().input().amount());
            // Axles only fit in front.
            for (Direction side : Direction.values()) {
                assertEquals(side == Direction.EAST, GTBurners.dieselEngines().getFirst().get().hasShaft(engine.getBlockState(), side));
            }
        });
    }

    @Test
    void toolsLookInsideAndEmptyThem(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var exchanger = site.site().place(site.center(), "heat_exchanger/invar", HeatExchangerBlockEntity.class);
            exchanger.process().input().fill(GTFluids.get("lava"), 100);
            exchanger.process().output().fill(GTFluids.get("ic2pahoehoelava"), 50);
            assertEquals(InteractionResult.SUCCESS, site.use(GTTools.MAGNIFYING_GLASS.get(), site.center(), Direction.UP));
            assertEquals(2, site.messages().size());
            // First what is cold, and only then the rest.
            site.use(GTTools.PLUNGER.get(), site.center(), Direction.UP);
            assertTrue(exchanger.process().output().isEmpty());
            assertEquals(100, exchanger.process().input().amount());
            site.use(GTTools.PLUNGER.get(), site.center(), Direction.UP);
            assertTrue(exchanger.process().input().isEmpty());
        });
    }

    @Test
    void theOutletOfAnExchangerIsNeverOnTop(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var exchanger = site.site().place(site.center(), "heat_exchanger/invar", HeatExchangerBlockEntity.class);
            for (Direction side : Direction.values()) {
                boolean works = site.use(GTTools.WRENCH.get(), site.center(), side) == InteractionResult.SUCCESS;
                assertEquals(side != Direction.UP, works);
                if (works) assertEquals(side, exchanger.outlet());
            }
            Block block = exchanger.getBlockState().getBlock();
            ServerPlayer player = site.player(new ItemStack(block));
            player.setYRot(0); // Looks to the south.
            for (float pitch : new float[] {-70, 0, 70}) {
                player.setXRot(pitch);
                var state = block.getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                        new BlockHitResult(Vec3.atCenterOf(site.center()), Direction.UP, site.center(), false)));
                assertEquals(pitch < -65 ? Direction.DOWN : Direction.NORTH, state.getValue(HeatExchangerBlock.FACING));
            }
            LivingEntity cow = EntityType.COW.create(site.site().level);
            exchanger.getBlockState().setValue(HeatExchangerBlock.ACTIVE, true).entityInside(site.site().level, site.center(), cow);
            assertEquals(8.4F, cow.getHealth(), 1e-5F);
        });
    }

    @Test
    void everythingIsSaved(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var engine = site.machine(site.center(), "diesel_engine/bronze", Direction.EAST, DieselEngineBlockEntity.class);
            engine.process().load(123);
            engine.process().input().fill(GTFluids.get("diesel"), 45);
            engine.process().output().fill(GTFluids.get("carbondioxide"), 67);
            engine.switchOn(false);
            var saved = engine.saveWithoutMetadata(server.registryAccess());
            var loaded = site.machine(site.center().above(), "diesel_engine/bronze", Direction.EAST, DieselEngineBlockEntity.class);
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(123, loaded.process().energy());
            assertEquals(45, loaded.process().input().amount());
            assertEquals(GTFluids.get("diesel"), loaded.process().input().fluid());
            assertEquals(67, loaded.process().output().amount());
            assertFalse(loaded.isSwitchedOn());
        });
    }

    /** Heat that a block does not take is gone, so nothing piles up in an exchanger below an oven that is done. */
    @Test
    void anOvenOnAnExchanger(MinecraftServer server) {
        TestSite.on(server, site -> {
            var exchanger = site.place(site.center(), "heat_exchanger_dense/invar", HeatExchangerBlockEntity.class);
            var oven = site.place(site.center().above(), "oven/steel", BasicMachineBlockEntity.class);
            // Without this, it would throw out what is done.
            site.level.setBlockAndUpdate(oven.getBlockPos().west(), Blocks.STONE.defaultBlockState());
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 2));
            int ticks = 0;
            while (oven.inventory().getStackInSlot(1).getCount() < 2) {
                fill(site, site.center(), Direction.EAST, "lava", 1);
                site.tick(1, exchanger, oven);
                assertTrue(ticks++ < 5_000, "Still raw");
            }
            GregTech.LOGGER.info("Two steaks on lava took {} ticks", ticks);
        });
    }

    static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    static IFluidHandler tank(TestSite site, BlockPos pos, Direction side) {
        return site.level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
    }

    static int fill(TestSite site, BlockPos pos, Direction side, String fluid, int amount) {
        return tank(site, pos, side).fill(fluid(fluid, amount), FluidAction.EXECUTE);
    }
}
