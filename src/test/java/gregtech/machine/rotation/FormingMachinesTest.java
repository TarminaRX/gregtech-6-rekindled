package gregtech.machine.rotation;

import gregtech.energy.EnergyType;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The machines that turn, cut, roll and bend, driven by real turbines, cranks, axles and gearboxes. */
@ExtendWith(EphemeralTestServerProvider.class)
class FormingMachinesTest {
    private static final int PATIENCE = 3000;
    /** What a bronze turbine likes best. */
    private static final int STEAM_PER_TICK = 96;
    /** The side that takes rotation, for a machine with its front to the north. */
    private static final Map<String, Direction> SHAFTS = Map.of("lathe", Direction.DOWN, "buzzsaw", Direction.SOUTH,
            "rolling_mill", Direction.SOUTH, "roll_bender", Direction.SOUTH, "roll_former", Direction.SOUTH,
            "cluster_mill", Direction.SOUTH, "wiremill", Direction.SOUTH, "sanding_machine", Direction.UP);

    @Test
    void thereAreFourTiersOfEach(MinecraftServer server) {
        SHAFTS.keySet().forEach(machine -> {
            assertEquals(List.of("bronze", "steel", "titanium", "tungstensteel"), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.getId().getPath().replace(machine + "/", "")).toList());
            assertEquals(List.of(32L, 128L, 512L, 2048L), GTMachines.basicMachines(machine).stream()
                    .map(tier -> tier.get().processSettings().limits().recommended()).toList());
        });
    }

    @Test
    void axlesConnectOnlyWhereTheShaftIs(MinecraftServer server) {
        RotationSite.on(server, site -> SHAFTS.forEach((machine, shaft) -> {
            site.site().place(site.center(), machine + "/bronze", BlockEntity.class);
            for (Direction side : Direction.values()) {
                site.build("axle/medium/bronze", site.center(), side);
                assertEquals(side == shaft, site.isConnected(site.center().relative(side), side.getOpposite()), machine + " " + side);
                site.site().level.removeBlock(site.center().relative(side), false);
            }
        }));
    }

    /** A turbine on the same level, two axles and a gearbox that turns the rotation up into the bottom of the lathe. */
    @Test
    void steamTurnsALatheAroundACorner(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BlockPos corner = site.center().below(2);
            BasicMachineBlockEntity lathe = machine(site, "lathe/bronze", material("ingot", "Copper", 1));
            var turbine = site.machine(corner.west(3), "turbine/steam/bronze", Direction.EAST, SteamTurbineBlockEntity.class);
            GearboxBlockEntity gearbox = site.gearbox(corner, "bronze", Direction.WEST, Direction.UP);
            site.build("axle/small/bronze", turbine.getBlockPos(), Direction.EAST);
            site.build("axle/small/bronze", corner.west(2), Direction.EAST);
            site.wrench(corner.west(), Direction.EAST);
            site.build("axle/small/bronze", corner, Direction.UP);
            assertFalse(site.isConnected(corner.above(), Direction.UP), "It was placed on the gearbox");
            site.wrench(corner.above(), Direction.UP);
            AxleBlockEntity[] axles = {site.axle(corner.west(2)), site.axle(corner.west()), site.axle(corner.above())};

            run(site, turbine, lathe, () -> {
                site.site().tick(1, axles);
                site.site().tick(1, gearbox, lathe);
            });
            assertHas(lathe, 1, material("stick", "Copper", 1));
            assertHas(lathe, 2, material("dustSmall", "Copper", 2));
            for (AxleBlockEntity axle : axles) assertFalse(axle.isRemoved());
        });
    }

    @Test
    void steamCutsWithWater(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity buzzsaw = machine(site, "buzzsaw/bronze", material("stickLong", "Copper", 1));
            assertEquals(0, buzzsaw.fluidAccess(Direction.UP).fill(new FluidStack(GTFluids.get("lava"), 1000), FluidAction.EXECUTE));
            buzzsaw.fluidAccess(Direction.UP).fill(new FluidStack(GTFluids.get("water"), 1000), FluidAction.EXECUTE);
            var turbine = turbineWithAxle(site);
            run(site, turbine, buzzsaw, () -> site.site().tick(1, site.axle(site.center().south()), buzzsaw));
            assertHas(buzzsaw, 1, material("stick", "Copper", 2));
            int quality = MaterialCatalog.get().material("Copper").toolQuality();
            assertEquals(1000 - 64 * (1 + quality), buzzsaw.inputs().fluids().getFirst().getAmount());
        });
    }

    @Test
    void steamDrawsFineWire(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity wiremill = machine(site, "wiremill/bronze", material("stick", "Copper", 2));
            var turbine = turbineWithAxle(site);
            run(site, turbine, wiremill, () -> site.site().tick(1, site.axle(site.center().south()), wiremill));
            assertHas(wiremill, 1, material("wireFine", "Copper", 4));
            run(site, turbine, wiremill, () -> site.site().tick(1, site.axle(site.center().south()), wiremill));
        });
    }

    /** It gives 16 RU, which is just enough for the smallest machine. */
    @Test
    void aCrankIsEnoughForBronze(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity mill = machine(site, "rolling_mill/bronze", material("ingot", "Copper", 1));
            site.build("crank", site.center(), Direction.SOUTH);
            BlockPos pos = site.center().south();
            CrankBlockEntity crank = (CrankBlockEntity) site.site().level.getBlockEntity(pos);
            ServerPlayer player = site.player(ItemStack.EMPTY);
            player.gameMode.useItemOn(player, site.site().level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            int ticks = 0;
            while (mill.inventory().getStackInSlot(1).isEmpty() && ticks++ < PATIENCE) site.site().tick(1, crank, mill);
            assertHas(mill, 1, material("plate", "Copper", 1));
        });
    }

    @Test
    void theDirectionDoesNotMatter(MinecraftServer server) {
        for (long speed : new long[] {32, -32}) {
            RotationSite.on(server, site -> {
                BasicMachineBlockEntity mill = machine(site, "rolling_mill/bronze", material("ingot", "Copper", 1));
                int ticks = 0;
                while (mill.inventory().getStackInSlot(1).isEmpty() && ticks++ < PATIENCE) {
                    turn(mill, speed, 1);
                    site.site().tick(1, mill);
                }
                assertHas(mill, 1, material("plate", "Copper", 1));
            });
        }
    }

    /**
     * More than twice the recommended speed is wasted with a noise, as with the settings the original comes with. The
     * machine stays whole, but an axle in between can break.
     */
    @Test
    void tooMuchSpeedIsWasted(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity mill = machine(site, "rolling_mill/bronze", material("ingot", "Copper", 1));
            site.site().tick(1, mill);
            assertEquals(3, turn(mill, 65, 3), "Everything is used up");
            assertEquals(3, turn(mill, -65, 3));
            assertEquals(0, mill.process().state().storedEnergy());
            for (int tick = 0; tick < 200; tick++) {
                turn(mill, 65, 1);
                site.site().tick(1, mill);
            }
            assertHas(mill, 0, material("ingot", "Copper", 1));
            assertFalse(mill.isRemoved());

            assertEquals(1, turn(mill, 64, 1));
            assertEquals(64, mill.process().state().storedEnergy());
        });
    }

    @Test
    void tooLittleSpeedDoesNothing(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity mill = machine(site, "rolling_mill/bronze", material("ingot", "Copper", 1));
            for (int tick = 0; tick < 200; tick++) {
                turn(mill, 15, 1);
                site.site().tick(1, mill);
            }
            assertHas(mill, 0, material("ingot", "Copper", 1));
        });
    }

    /** The axle in front of the machine stands 64 RU, so it comes off before the machine even notices. */
    @Test
    void anAxleBreaksBeforeTheMachineDoes(MinecraftServer server) {
        RotationSite.on(server, site -> {
            BasicMachineBlockEntity mill = machine(site, "rolling_mill/bronze", material("ingot", "Copper", 1));
            AxleBlockEntity axle = site.row(site.center().south(), Direction.SOUTH, 1, "small/bronze")[0];
            site.site().tick(1, axle);
            axle.energyReceiver(Direction.SOUTH).insert(EnergyType.ROTATION, 65, 1, false);
            assertTrue(axle.isRemoved());
            assertFalse(mill.isRemoved());
        });
    }

    private static long turn(BasicMachineBlockEntity machine, long speed, long packets) {
        return machine.energyReceiver(Direction.SOUTH).insert(EnergyType.ROTATION, speed, packets, false);
    }

    /** Gives a turbine the steam it likes best until the machine has made something. */
    private static void run(RotationSite site, SteamTurbineBlockEntity turbine, BasicMachineBlockEntity machine, Runnable others) {
        int outputs = machine.inventory().getStackInSlot(1).getCount();
        int tick = 0;
        while (machine.inventory().getStackInSlot(1).getCount() == outputs) {
            assertTrue(tick++ < PATIENCE, "Nothing came out");
            var tank = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, turbine.getBlockPos(),
                    site.site().level.getBlockState(turbine.getBlockPos()).getValue(ConverterBlock.FACING).getOpposite());
            tank.fill(new FluidStack(GTFluids.get("steam"), STEAM_PER_TICK), FluidAction.EXECUTE);
            site.site().tick(1, turbine);
            others.run();
        }
    }

    /** Behind the machine, with an axle in between. */
    private static SteamTurbineBlockEntity turbineWithAxle(RotationSite site) {
        var turbine = site.machine(site.center().south(2), "turbine/steam/bronze", Direction.NORTH, SteamTurbineBlockEntity.class);
        site.build("axle/small/bronze", turbine.getBlockPos(), Direction.NORTH);
        site.wrench(site.center().south(), Direction.NORTH);
        assertTrue(site.isConnected(site.center().south(), Direction.NORTH));
        return turbine;
    }

    /** With its front to the north. The block on its right keeps it from giving its results to anything. */
    private static BasicMachineBlockEntity machine(RotationSite site, String name, ItemStack input) {
        site.site().level.setBlockAndUpdate(site.center().west(), Blocks.STONE.defaultBlockState());
        BasicMachineBlockEntity machine = site.site().place(site.center(), name, BasicMachineBlockEntity.class);
        machine.inventory().setStackInSlot(0, input);
        return machine;
    }

    private static void assertHas(BasicMachineBlockEntity machine, int slot, ItemStack expected) {
        ItemStack actual = machine.inventory().getStackInSlot(slot);
        assertTrue(ItemStack.matches(expected, actual), () -> expected + " but was " + actual);
    }

    private static ItemStack material(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }
}
