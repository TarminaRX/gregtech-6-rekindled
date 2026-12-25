package gregtech.machine;

import gregtech.GregTech;
import gregtech.cover.CoverTicker;
import gregtech.cover.Covers;
import gregtech.cover.Switchable;
import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.machine.burningbox.BurningBoxBlock;
import gregtech.machine.burningbox.FluidBurningBoxBlockEntity;
import gregtech.machine.electric.ElectricConverterBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.fuel.DieselEngineBlockEntity;
import gregtech.machine.multiblock.LargeMachineBlockEntity;
import gregtech.machine.multiblock.MultiblockSite;
import gregtech.machine.rotation.SteamTurbineBlockEntity;
import gregtech.machine.steam.SteamEngineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines that switch what gives them energy, see {@link SwitchableSource}. */
@ExtendWith(EphemeralTestServerProvider.class)
class SwitchedSourcesTest {
    private static final int LONGEST_JOB = 3_000;

    /** An automatic switch on the machine, and a source next to it. */
    private record Chain(ElectricSite site, BasicMachineBlockEntity machine, BlockEntity source) {
        Chain {
            Covers.install(machine, Direction.NORTH, new ItemStack(BuiltInRegistries.ITEM.get(GregTech.id("cover/auto_switch"))));
        }

        /** Covers go first, as in the game. */
        void tick() {
            CoverTicker.tick(site.site().level, site.site().level.getGameTime());
            site.tick(source, machine);
        }

        boolean isOn() {
            return ((Switchable) source).isSwitchedOn();
        }

        /** Lets it work until it is done, and counts how often the source goes on or off. */
        int work(Runnable supply) {
            int changes = 0;
            boolean wasOn = isOn();
            int idle = 0;
            for (int tick = 0; tick < LONGEST_JOB && idle < 200; tick++) {
                supply.run();
                tick();
                if (isOn() != wasOn) changes++;
                wasOn = isOn();
                idle = machine.isSwitchedOn() ? 0 : idle + 1;
            }
            assertEquals(200, idle, "It never got done");
            return changes;
        }
    }

    @Test
    void aDieselEngineSavesItsFuel(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var mixer = site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            var engine = site.machine(site.center().below(), "diesel_engine/bronze", Direction.UP, DieselEngineBlockEntity.class);
            Chain chain = new Chain(site, mixer, engine);
            engine.fluidAccess(Direction.EAST).fill(fluid("diesel", 160), FluidAction.EXECUTE);

            chain.work(() -> {});
            assertFalse(engine.isSwitchedOn(), "There is nothing to do");
            long fuel = engine.process().input().amount();
            for (int i = 0; i < 1_000; i++) chain.tick();
            assertEquals(fuel, engine.process().input().amount());

            for (int job = 1; job <= 2; job++) {
                mixer.fluidAccess(Direction.UP).fill(fluid("water", 500), FluidAction.EXECUTE);
                mixer.inventory().setStackInSlot(0, dust("Concrete", 1));
                assertEquals(2, chain.work(() -> {}), "Once on and once off again");
                assertEquals(144 * job, mixer.fluidAccess(Direction.SOUTH).getFluidInTank(0).getAmount());
                assertFalse(engine.isSwitchedOn());
                assertTrue(engine.process().energy() < engine.process().rate(), "What it had burnt is used up, and nothing else");
            }
            long used = fuel - engine.process().input().amount();
            GregTech.LOGGER.info("Two batches of concrete took {} L of diesel", used);
            // A batch is 256 RU, and a litre 448. What an engine has burnt when it stops is lost, as in the original.
            assertTrue(used > 0 && used < 10, used + " L");
        });
    }

    @Test
    void aHeaterStopsTakingCurrent(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var oven = site.site().place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            // Without this, it would throw out what is done.
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            var heater = site.machine(site.center().below(), "heater/electric/lv", Direction.UP, ElectricConverterBlockEntity.class);
            Chain chain = new Chain(site, oven, heater);
            long[] used = new long[1];
            Runnable current = () -> used[0] += heater.insert(EnergyType.ELECTRICITY, 32, 1, false);
            chain.work(current);
            used[0] = 0;
            for (int i = 0; i < 100; i++) {
                current.run();
                chain.tick();
            }
            assertEquals(0, used[0]);
            for (int job = 1; job <= 2; job++) {
                oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 5));
                assertEquals(2, chain.work(current));
                assertEquals(5 * job, oven.inventory().getStackInSlot(1).getCount());
            }
            // Ten steaks are 160 packets. With a full outlet, an oven only gives up after 40 ticks.
            assertTrue(used[0] >= 160 && used[0] <= 160 + 2 * 40, used[0] + " packets");
        });
    }

    /** Only a lighter gets a gas flame going again. */
    @Test
    void aGasFlameGoesOutWhenTheMealIsDone(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var oven = site.site().place(site.center(), "oven/steel", BasicMachineBlockEntity.class);
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
            var box = site.site().place(site.center().below(), "burning_box/gas/steel", FluidBurningBoxBlockEntity.class);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 5));
            Chain chain = new Chain(site, oven, box);
            box.fluidAccess(null).fill(fluid("methane", 320), FluidAction.EXECUTE);
            site.site().level.setBlockAndUpdate(box.getBlockPos(), box.getBlockState().setValue(BurningBoxBlock.LIT, true));
            assertEquals(1, chain.work(() -> {}));
            assertEquals(5, oven.inventory().getStackInSlot(1).getCount());
            int gas = box.fuel().getAmount();
            assertTrue(gas > 0);
            oven.inventory().setStackInSlot(0, new ItemStack(Items.BEEF, 5));
            for (int i = 0; i < 100; i++) chain.tick();
            assertTrue(oven.isSwitchedOn());
            assertFalse(chain.isOn());
            assertEquals(gas, box.fuel().getAmount());
        });
    }

    @Test
    void steamStaysInThePipe(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var mixer = site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            var turbine = site.machine(site.center().below(), "turbine/steam/bronze", Direction.UP, SteamTurbineBlockEntity.class);
            mixer.switchOn(false);
            assertFalse(turbine.isSwitchedOn());
            assertEquals(0, turbine.fluidAccess(Direction.DOWN).fill(fluid("steam", 100), FluidAction.EXECUTE));
            var loaded = turbine.saveWithoutMetadata(server.registryAccess());
            assertTrue(loaded.getBoolean("switched_off"));
            mixer.switchOn(true);
            assertTrue(turbine.fluidAccess(Direction.DOWN).fill(fluid("steam", 100), FluidAction.EXECUTE) > 0);

            var press = site.site().place(site.center().above(3), "compressor/bronze", BasicMachineBlockEntity.class);
            Direction inlet = inletOf(press);
            var engine = site.machine(press.getBlockPos().relative(inlet), "engine/steam/bronze", inlet.getOpposite(), SteamEngineBlockEntity.class);
            press.switchOn(false);
            assertTrue(engine.process().isStopped());
            press.switchOn(true);
            assertFalse(engine.process().isStopped());
        });
    }

    private static Direction inletOf(BasicMachineBlockEntity machine) {
        for (Direction side : Direction.values()) if (machine.energyReceiver(side) != null) return side;
        throw new AssertionError("Takes no energy");
    }

    /** Only what points at the machine and gives the right energy, and also what comes later or through an extender. */
    @Test
    void onlyTheSourcesOfThisMachineAreSwitched(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var mixer = site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            BlockPos below = site.center().below();
            var aside = site.machine(below, "diesel_engine/bronze", Direction.EAST, DieselEngineBlockEntity.class);
            mixer.switchOn(false);
            assertTrue(aside.isSwitchedOn());
            var heater = site.machine(below, "heater/electric/lv", Direction.UP, ElectricConverterBlockEntity.class);
            site.tick(mixer);
            assertTrue(heater.isSwitchedOn());
            // A new one is found out about in the next tick.
            var engine = site.machine(below, "diesel_engine/bronze", Direction.UP, DieselEngineBlockEntity.class);
            assertTrue(engine.isSwitchedOn());
            site.tick(mixer);
            assertFalse(engine.isSwitchedOn());
            // Whoever switches the engine by hand is overruled after the next change, but not before.
            engine.switchOn(true);
            site.tick(mixer);
            assertTrue(engine.isSwitchedOn());
            site.site().level.updateNeighborsAt(below, Blocks.STONE);
            site.tick(mixer);
            assertFalse(engine.isSwitchedOn());
            // When the machine is gone, the engine runs again.
            site.site().level.removeBlock(site.center(), false);
            assertTrue(engine.isSwitchedOn());

            var far = site.machine(below.below(), "diesel_engine/bronze", Direction.UP, DieselEngineBlockEntity.class);
            site.machine(below, "extender/universal", Direction.UP, BlockEntity.class);
            var second = site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            second.switchOn(false);
            assertFalse(far.isSwitchedOn());
        });
    }

    /** An idle machine without a cover leaves its source running. */
    @Test
    void aMachineOnlyPassesOnThatItIsOff(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var mixer = site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class);
            var engine = site.machine(site.center().below(), "diesel_engine/bronze", Direction.UP, DieselEngineBlockEntity.class);
            for (int i = 0; i < 1_000; i++) site.tick(engine, mixer);
            assertTrue(engine.isSwitchedOn());
        });
    }

    /** A transformer keeps its energy, so it does not have to stop. */
    @Test
    void transformersDoNotListen(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var transformer = site.machine(site.center(), "transformer/electric/lv_mv", Direction.UP, ElectricConverterBlockEntity.class);
            transformer.followMachine(false);
            assertTrue(transformer.isSwitchedOn());
            transformer.switchOn(false);
            assertFalse(transformer.isSwitchedOn());
        });
    }

    private record Place(int x, int y, int z, Direction towardsMachine) {}

    /** The places in {@code updateAdjacentToggleableEnergySources} of the original's nine large machines. */
    private static List<Place> places(int number, BlockPos main, Direction front) {
        int back = switch (number) {
            case 17107 -> 5;
            case 17108, 17109, 17114 -> 2;
            default -> 1;
        };
        BlockPos middle = main.relative(front.getOpposite(), back);
        List<Place> places = new ArrayList<>();
        switch (number) {
            case 17100, 17102 -> {
                places.add(new Place(middle.getX(), main.getY() - 1, middle.getZ(), Direction.UP));
                places.add(new Place(middle.getX(), main.getY() + 2, middle.getZ(), Direction.DOWN));
            }
            case 17103 -> places.add(new Place(middle.getX(), main.getY() - 1, middle.getZ(), Direction.UP));
            case 17101, 17111 -> {
                for (int i = 0; i < 9; i++) places.add(new Place(middle.getX() - 1 + i / 3, main.getY() - 2, middle.getZ() - 1 + i % 3, Direction.UP));
            }
            default -> {
                int distance = number == 17107 ? 2 : 3;
                boolean alongX = front.getAxis() == Direction.Axis.X;
                places.add(new Place(middle.getX() - (alongX ? 0 : distance), main.getY() + 1, middle.getZ() - (alongX ? distance : 0), alongX ? Direction.SOUTH : Direction.EAST));
                places.add(new Place(middle.getX() + (alongX ? 0 : distance), main.getY() + 1, middle.getZ() + (alongX ? distance : 0), alongX ? Direction.NORTH : Direction.WEST));
            }
        }
        return places;
    }

    @Test
    void largeMachinesSwitchWhatIsInTheUsualPlaces(MinecraftServer server) {
        MultiblockSite.on(server, site -> {
            for (int number : new int[] {17100, 17101, 17102, 17103, 17107, 17108, 17109, 17111, 17114}) {
                for (Direction front : Direction.Plane.HORIZONTAL) {
                    site.clear();
                    // With room for the longest one, whichever way it lies.
                    BlockPos pos = site.center().relative(front, 3);
                    var machine = site.build(number, pos, front, LargeMachineBlockEntity.class);
                    String source = switch (number) {
                        case 17101 -> "heater/electric/lv";
                        case 17103 -> "dynamo/electric/lv";
                        case 17111 -> "cooler/electric/lv";
                        default -> "diesel_engine/bronze";
                    };
                    List<Place> places = places(number, pos, front);
                    List<Switchable> sources = new ArrayList<>();
                    for (Place place : places) {
                        BlockPos at = new BlockPos(place.x, place.y, place.z);
                        assertTrue(site.state(at).isAir(), number + " is in its own way at " + at);
                        BlockState state = block(source).defaultBlockState().setValue(BlockStateProperties.FACING, place.towardsMachine);
                        site.level().setBlockAndUpdate(at, state);
                        sources.add((Switchable) site.level().getBlockEntity(at));
                    }
                    machine.switchOn(false);
                    sources.forEach(one -> assertFalse(one.isSwitchedOn(), number + " facing " + front));
                    machine.switchOn(true);
                    sources.forEach(one -> assertTrue(one.isSwitchedOn(), number + " facing " + front));
                }
            }
        });
    }

    /** With electricity for the igniter and power for the mixer, nobody has to come by with a lighter. */
    @Test
    void anIgniterLightsABurnerMixer(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var mixer = site.site().place(site.center(), "burner_mixer/bronze", BasicMachineBlockEntity.class);
            BlockEntity igniter = site.machine(site.center().east(), "automatic_igniter/lv", Direction.WEST, BlockEntity.class);
            Runnable turn = () -> {
                mixer.energyReceiver(Direction.DOWN).insert(EnergyType.ROTATION, 16, 1, false);
                site.tick(igniter, mixer);
            };
            for (int refill = 0; refill < 2; refill++) {
                for (String gas : new String[] {"hydrogen", "oxygen"}) mixer.fluidAccess(Direction.UP).fill(fluid(gas, 100_000), FluidAction.EXECUTE);
                for (int i = 0; i < 100; i++) turn.run();
                assertEquals(MachineActivity.RUNNING, mixer.activity(), "Nobody has lit it");
                assertEquals(1, site.insert(igniter.getBlockPos(), Direction.UP, EnergyType.ELECTRICITY, 32, 1));
                for (int i = 0; i < 12; i++) turn.run();
                assertEquals(MachineActivity.ACTIVE, mixer.activity());
                for (int i = 0; i < 2_000; i++) turn.run();
                // Now it has nothing left to burn, and goes out when it stands still for long enough.
                for (int i = 0; i < 100; i++) site.tick(igniter, mixer);
            }
        });
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(GregTech.id(id));
    }

    private static FluidStack fluid(String name, int amount) {
        return new FluidStack(GTFluids.get(name), amount);
    }

    private static ItemStack dust(String material, int count) {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), count);
    }
}
