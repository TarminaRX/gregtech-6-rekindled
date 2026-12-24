package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.basic.MachineActivity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines that shred, wash, mix and weave, turned by a turbine or a crank. Both give 16 units in a tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class SpinningMachinesTest {
    private static final int POWER = 16;
    /** Making concrete takes 16 ticks with 16 units, and a bronze mixer does it four times in a row. */
    private static final int BATCH = 4;
    private static final int BATCH_TICKS = BATCH * 16;
    private static final int CONCRETE = 144;

    @Test
    void allTiersExist(MinecraftServer server) {
        for (String machine : List.of("shredder", "centrifuge", "mixer", "burner_mixer", "pressure_washer", "sluice", "loom")) {
            assertEquals(List.of("bronze", "steel", "titanium", "tungstensteel").stream().map(tier -> machine + "/" + tier).toList(),
                    GTMachines.basicMachines(machine).stream().map(block -> block.getId().getPath()).toList());
            GTMachines.basicMachines(machine).forEach(block -> assertEquals(EnergyType.ROTATION, block.get().processSettings().energyType()));
        }
    }

    /** A mixer on an axle on a steam turbine. */
    private record Mixer(RotationSite site, SteamTurbineBlockEntity turbine, AxleBlockEntity axle, BasicMachineBlockEntity machine) {
        static Mixer build(RotationSite site) {
            BlockPos pos = site.center();
            SteamTurbineBlockEntity turbine = site.machine(pos.below(2), "turbine/steam/bronze", Direction.UP, SteamTurbineBlockEntity.class);
            AxleBlockEntity axle = site.row(pos.below(), Direction.UP, 1, "small/bronze")[0];
            Mixer mixer = new Mixer(site, turbine, axle, site.site().place(pos, "mixer/bronze", BasicMachineBlockEntity.class));
            // Until the turbine has got going.
            while (mixer.axle.energyLastTick() < POWER) mixer.tick(1);
            return mixer;
        }

        void tick(int times) {
            for (int i = 0; i < times; i++) {
                turbine.fluidAccess(Direction.DOWN).fill(new FluidStack(GTFluids.get("steam"), 48), FluidAction.EXECUTE);
                site.site().tick(1, turbine, axle, machine);
            }
        }

        void fill(int concrete, int water) {
            tank(Direction.UP).fill(new FluidStack(GTFluids.get("water"), water), FluidAction.EXECUTE);
            machine.inventory().setStackInSlot(0, dust("Concrete", concrete));
        }

        IFluidHandler tank(Direction side) {
            return machine.fluidAccess(side);
        }

        int output() {
            return tank(Direction.SOUTH).getFluidInTank(0).getAmount();
        }
    }

    @Test
    void aTurbineMixesConcrete(MinecraftServer server) {
        RotationSite.on(server, site -> {
            Mixer mixer = Mixer.build(site);
            assertEquals(MachineActivity.RUNNING, mixer.machine.activity());
            mixer.fill(5, 4000);
            mixer.tick(1);
            assertEquals(MachineActivity.ACTIVE, mixer.machine.activity());
            assertEquals(1, mixer.machine.inventory().getStackInSlot(0).getCount());
            assertEquals(4000 - BATCH * 500, mixer.tank(Direction.UP).getFluidInTank(0).getAmount());
            mixer.tick(BATCH_TICKS - 2);
            assertEquals(0, mixer.output());
            mixer.tick(1);
            assertEquals(BATCH * CONCRETE, mixer.output());
            // The last one takes only a quarter of the time.
            mixer.tick(BATCH_TICKS / BATCH);
            assertEquals((BATCH + 1) * CONCRETE, mixer.output());
            mixer.tick(2);
            assertEquals(MachineActivity.RUNNING, mixer.machine.activity());
        });
    }

    @Test
    void aFullTankStopsAMixer(MinecraftServer server) {
        RotationSite.on(server, site -> {
            Mixer mixer = Mixer.build(site);
            // 16,000 is full, and the last batch may go above that.
            int batches = Math.ceilDiv(16_000, BATCH * CONCRETE);
            for (int i = 0; i < batches; i++) {
                mixer.fill(BATCH, 2000);
                mixer.tick(BATCH_TICKS);
            }
            assertEquals(batches * BATCH * CONCRETE, mixer.output());
            mixer.fill(BATCH, 2000);
            mixer.tick(BATCH_TICKS);
            assertEquals(MachineActivity.RUNNING, mixer.machine.activity());
            assertEquals(BATCH, mixer.machine.inventory().getStackInSlot(0).getCount());

            mixer.tank(Direction.SOUTH).drain(BATCH * CONCRETE, FluidAction.EXECUTE);
            mixer.tick(BATCH_TICKS);
            assertEquals(batches * BATCH * CONCRETE, mixer.output());
            assertTrue(mixer.machine.inventory().getStackInSlot(0).isEmpty());
        });
    }

    @Test
    void savingInTheMiddleOfAJobLosesNothing(MinecraftServer server) {
        RotationSite.on(server, site -> {
            Mixer mixer = Mixer.build(site);
            mixer.fill(BATCH, 3000);
            mixer.tick(BATCH_TICKS / 2);
            CompoundTag saved = mixer.machine.saveWithoutMetadata(site.site().level.registryAccess());
            site.site().level.removeBlock(site.center(), false);
            var loaded = new Mixer(site, mixer.turbine, mixer.axle, site.site().place(site.center(), "mixer/bronze", BasicMachineBlockEntity.class));
            loaded.machine.loadWithComponents(saved, site.site().level.registryAccess());
            assertEquals(1000, loaded.tank(Direction.UP).getFluidInTank(0).getAmount());
            loaded.tick(BATCH_TICKS / 2 - 1);
            assertEquals(0, loaded.output());
            loaded.tick(1);
            assertEquals(BATCH * CONCRETE, loaded.output());
        });
    }

    /** Two inputs of the same dust come out of two slots. */
    @Test
    void quartziteIsRockAndSand(MinecraftServer server) {
        RotationSite.on(server, site -> {
            Mixer mixer = Mixer.build(site);
            mixer.tank(Direction.UP).fill(new FluidStack(GTFluids.get("water"), 1000), FluidAction.EXECUTE);
            mixer.machine.inventory().setStackInSlot(0, dust("Quartzite", 3));
            mixer.machine.inventory().setStackInSlot(1, dust("Quartzite", 7));
            mixer.machine.inventory().setStackInSlot(2, MaterialItemLookup.stack("dustSmall", MaterialCatalog.get().material("Clay"), 1));
            mixer.tick(128);
            assertEquals(1000, mixer.output());
            assertEquals(1, mixer.machine.inventory().getStackInSlot(0).getCount());
            assertEquals(1, mixer.machine.inventory().getStackInSlot(1).getCount());
        });
    }

    /** Milk comes from above, and cream leaves on the left. The front is in the north. */
    @Test
    void aPlayerTurnsACentrifuge(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos pos = site.center();
            AxleBlockEntity axle = site.row(pos.below(), Direction.UP, 1, "small/bronze")[0];
            CrankBlockEntity crank = site.machine(pos.below(2), "crank", Direction.UP, CrankBlockEntity.class);
            BasicMachineBlockEntity centrifuge = site.site().place(pos, "centrifuge/bronze", BasicMachineBlockEntity.class);
            ServerPlayer player = site.player(ItemStack.EMPTY);
            use(site, player, crank.getBlockPos());

            tank(centrifuge, Direction.UP).fill(new FluidStack(GTFluids.get("milk"), 100), FluidAction.EXECUTE);
            BlockEntity[] all = {crank, axle, centrifuge};
            // The axle passes on nothing in its first tick.
            site.site().tick(2 + 16, all);
            IFluidHandler cream = tank(centrifuge, Direction.EAST);
            assertEquals(50, cream.getFluidInTank(0).getAmount());
            site.site().tick(16, all);
            assertEquals(100, cream.getFluidInTank(0).getAmount());
            assertTrue(cream.getFluidInTank(0).is(GTFluids.get("grcmilk.cream")));
        });
    }

    /** Plutonium takes 1024 units in a tick, and a machine of bronze can take in 64. */
    @Test
    void aMachineRefusesWhatIsTooHardForIt(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity centrifuge = site.site().place(site.center(), "centrifuge/bronze", BasicMachineBlockEntity.class);
            ItemStack plutonium = MaterialItemLookup.stack("crushedCentrifuged", MaterialCatalog.get().material("Plutonium"), 1);
            assertEquals(1024, centrifuge.recipes().find(null, List.of(plutonium)).orElseThrow().energyPerTick());
            centrifuge.inventory().setStackInSlot(0, plutonium.copy());
            turn(site, centrifuge, 10);
            assertEquals(MachineActivity.RUNNING, centrifuge.activity());
            assertTrue(ItemStack.matches(plutonium, centrifuge.inventory().getStackInSlot(0)));
        });
    }

    /** It only starts with a flame, and then goes on for as long as there is something to do. */
    @Test
    void aBurnerMixerHasToBeLit(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity mixer = site.site().place(site.center(), "burner_mixer/bronze", BasicMachineBlockEntity.class);
            IFluidHandler tank = tank(mixer, Direction.UP);
            tank.fill(new FluidStack(GTFluids.get("hydrogen"), 100_000), FluidAction.EXECUTE);
            tank.fill(new FluidStack(GTFluids.get("oxygen"), 100_000), FluidAction.EXECUTE);
            turn(site, mixer, 100);
            assertEquals(MachineActivity.RUNNING, mixer.activity());

            ItemStack charge = new ItemStack(Items.FIRE_CHARGE, 2);
            use(site, site.player(charge), site.center());
            assertTrue(site.site().level.getBlockState(site.center().above()).isAir(), "The fire is inside");
            turn(site, mixer, 1);
            assertEquals(MachineActivity.ACTIVE, mixer.activity());
            turn(site, mixer, 1000);
            // Without power for longer than the flame lasts, somebody has to light it again.
            site.site().tick(50, mixer);
            tank.fill(new FluidStack(GTFluids.get("hydrogen"), 100_000), FluidAction.EXECUTE);
            tank.fill(new FluidStack(GTFluids.get("oxygen"), 100_000), FluidAction.EXECUTE);
            turn(site, mixer, 100);
            assertEquals(MachineActivity.RUNNING, mixer.activity());
        });
    }

    private static void turn(RotationSite site, BasicMachineBlockEntity machine, int ticks) {
        for (int i = 0; i < ticks; i++) {
            machine.energyReceiver(Direction.DOWN).insert(EnergyType.ROTATION, POWER, 1, false);
            site.site().tick(1, machine);
        }
    }

    private static void use(RotationSite site, ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, site.site().level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static IFluidHandler tank(BasicMachineBlockEntity machine, Direction side) {
        return machine.fluidAccess(side);
    }

    private static ItemStack dust(String material, int count) {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), count);
    }
}
