package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTools;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs canning machines, injectors and electrolyzers on real cables, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class CanningMachinesTest {
    private static final int LONGEST_WAIT = 5_000;

    /** From west to east: a battery box, a cable, and a canning machine that shows it its back. */
    private record Setup(ElectricSite site, BatteryBoxBlockEntity box, BlockPos cable, BasicMachineBlockEntity machine, BatteryItem battery) {
        static Setup build(ElectricSite site, String voltage, String metal) {
            BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/" + voltage, Direction.EAST, BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/" + voltage)).findFirst().orElseThrow().get();
            for (int slot = 0; slot < 2; slot++) box.inventory().setStackInSlot(slot, battery.withEnergy(battery.capacity()));
            BlockPos cable = site.center().east();
            BasicMachineBlockEntity machine = place(site, cable.east(), "canning_machine/lv");
            site.build("cable_gt02/" + metal, box.getBlockPos(), Direction.EAST);
            site.use(GTTools.WIRE_CUTTER.get(), cable, Direction.EAST);
            site.load(cable);
            assertTrue(site.isConnected(cable, Direction.EAST));
            return new Setup(site, box, cable, machine, battery);
        }

        void tick() {
            site.tick(box, machine);
        }

        long stored() {
            return box.process().energy() + battery.stored(box.inventory().getStackInSlot(0)) + battery.stored(box.inventory().getStackInSlot(1));
        }
    }

    /** One that looks to the east. */
    private static BasicMachineBlockEntity place(ElectricSite site, BlockPos pos, String id) {
        Block block = BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow();
        site.site().level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** Canning machines push what they have done out to their right, which is north here. */
    private static ChestBlockEntity chestFor(ElectricSite site, BasicMachineBlockEntity machine) {
        site.site().level.setBlockAndUpdate(machine.getBlockPos().north(), Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(machine.getBlockPos().north());
    }

    private static ItemStack stack(String path, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(GregTech.id(path)).orElseThrow(), count);
    }

    private static int fill(ElectricSite site, BlockEntity machine, Direction side, String fluid, int amount) {
        var access = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, machine.getBlockPos(), side);
        return access == null ? 0 : access.fill(new FluidStack(GTFluids.get(fluid), amount), FluidAction.EXECUTE);
    }

    @Test
    void aBatteryBoxFillsTheCellsOfTheNextBattery(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Setup setup = Setup.build(site, "lv", "tin");
            BasicMachineBlockEntity machine = setup.machine;
            machine.inventory().setStackInSlot(0, stack("battery_cell/lead_acid/empty", 3));
            ChestBlockEntity chest = chestFor(site, machine);
            Item filled = stack("battery_cell/lead_acid/filled", 1).getItem();
            assertEquals(0, fill(site, machine, Direction.WEST, "sulfuricacid", 1000), "The back is for electricity");
            assertEquals(5000, fill(site, machine, Direction.UP, "sulfuricacid", 5000));
            long before = setup.stored();
            int ticks = 0;
            while (chest.countItem(filled) < 2) {
                setup.tick();
                assertTrue(++ticks < LONGEST_WAIT, machine.process().state() + " " + machine.inputs() + " " + machine.activity());
            }
            long used = before - setup.stored();
            GregTech.LOGGER.info("Two cells took {} ticks and {} EU", ticks, used);
            // There is not enough acid left for the third.
            for (int i = 0; i < 100; i++) setup.tick();
            assertEquals(1, machine.inventory().getStackInSlot(0).getCount());
            assertEquals(1000, machine.inputs().fluids().getFirst().getAmount());
            // Each cell takes 31 ticks at 16 EU.
            assertTrue(used >= 2 * 31 * 16, used + " EU");
        });
    }

    @Test
    void onlyOneSideTakesElectricity(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            checkSide(site, "canning_machine/lv", Direction.WEST);
            checkSide(site, "injector/lv", Direction.WEST);
            checkSide(site, "electrolyzer/lv", Direction.DOWN);
        });
    }

    /** The machine looks to the east. */
    private static void checkSide(ElectricSite site, String id, Direction input) {
        BlockPos pos = site.center();
        place(site, pos, id);
        for (Direction side : Direction.values()) {
            if (side == input) assertNotNull(site.receiver(pos, side), id + " " + side);
            else assertNull(site.receiver(pos, side), id + " " + side);
            // A cable that is attached to the machine connects by itself, but only finds something on one side.
            site.wire(pos.relative(side), "cable_gt01/tin", side, side.getOpposite());
            assertEquals(side == input ? 1 : 0, site.insert(pos.relative(side), side, EnergyType.ELECTRICITY, 32, 1), id + " " + side);
            site.site().level.removeBlock(pos.relative(side), false);
        }
    }

    @Test
    void aDynamoFillsADrum(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var dynamo = site.machine(site.center(), "dynamo/electric/lv", Direction.EAST, ElectricConverterBlockEntity.class);
            BlockPos cable = site.center().east();
            var machine = place(site, cable.east(), "canning_machine/lv");
            site.build("cable_gt01/tin", dynamo.getBlockPos(), Direction.EAST);
            site.use(GTTools.WIRE_CUTTER.get(), cable, Direction.EAST);
            site.load(cable);
            ItemStack drum = stack("drum/bronze", 1);
            int capacity = FluidContainers.fill(drum, new FluidStack(GTFluids.get("water"), Integer.MAX_VALUE)).orElseThrow().amount();
            machine.inventory().setStackInSlot(1, drum);
            assertEquals(capacity, fill(site, machine, Direction.UP, "water", capacity));
            ChestBlockEntity chest = chestFor(site, machine);
            int ticks = 0;
            while (chest.isEmpty()) {
                site.insert(dynamo.getBlockPos(), Direction.WEST, EnergyType.ROTATION, 32, 1);
                site.tick(dynamo, machine);
                assertTrue(++ticks < LONGEST_WAIT, machine.process().state() + " " + machine.inputs() + " " + machine.activity());
            }
            // A drum takes 16 EU for every 64 L. The dynamo makes 22 V, and the cable takes one of them.
            assertEquals(Math.ceilDiv(capacity / 64 * 16, 21), ticks);
            ItemStack full = chest.getItem(0);
            assertEquals(capacity, FluidContainers.contentsOf(full).getAmount());
            assertTrue(machine.inputs().fluids().getFirst().isEmpty());
        });
    }

    @Test
    void waterIsSplit(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var machine = place(site, site.center(), "electrolyzer/lv");
            machine.inventory().setStackInSlot(0, GTSelectorTags.all().getFirst().toStack());
            assertEquals(3000, fill(site, machine, Direction.UP, "ic2distilledwater", 3000));
            int ticks = 0;
            do {
                assertEquals(1, site.insert(site.center(), Direction.DOWN, EnergyType.ELECTRICITY, 32, 1));
                site.tick(machine);
                ticks++;
            } while ((machine.process().hasJob() || !machine.inputs().fluids().getFirst().isEmpty()) && ticks < LONGEST_WAIT);
            // 15 L take 19 ticks at 16 EU. A tick has 32 EU, and what one job does not need helps the next.
            assertEquals(3000 / 15 * 19 * 16 / 32, ticks);
            // Fluids come out on the left, right, top and bottom do nothing by themselves.
            var access = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, site.center(), Direction.SOUTH);
            List<FluidStack> made = IntStream.range(0, access.getTanks()).mapToObj(access::getFluidInTank).filter(fluid -> !fluid.isEmpty()).toList();
            assertEquals(2, made.size());
            assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("hydrogen"), 2000), made.get(0)), made.toString());
            assertTrue(FluidStack.matches(new FluidStack(GTFluids.get("oxygen"), 1000), made.get(1)), made.toString());
            assertEquals(1, machine.inventory().getStackInSlot(0).getCount(), "The tag stays");
        });
    }

    /** As in the original with its default settings: a lot of noise, and all of the electricity is lost. */
    @Test
    void tooMuchVoltageIsWasted(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Setup setup = Setup.build(site, "mv", "copper");
            setup.machine.inventory().setStackInSlot(0, stack("battery_cell/lead_acid/empty", 1));
            fill(site, setup.machine, Direction.UP, "sulfuricacid", 2000);
            long before = setup.stored();
            for (int i = 0; i < 200; i++) setup.tick();
            assertTrue(setup.stored() < before, "The box gave something");
            assertFalse(setup.machine.isRemoved());
            assertEquals(0, setup.machine.process().state().storedEnergy());
            assertEquals(1, setup.machine.inventory().getStackInSlot(0).getCount());
            // Twice its own voltage is still fine.
            assertEquals(1, site.insert(setup.machine.getBlockPos(), Direction.WEST, EnergyType.ELECTRICITY, 64, 5));
            assertEquals(64, setup.machine.process().state().storedEnergy());
            assertEquals(5, site.insert(setup.machine.getBlockPos(), Direction.WEST, EnergyType.ELECTRICITY, 65, 5));
            assertEquals(64, setup.machine.process().state().storedEnergy());
        });
    }

    /** What comes out of one container can go straight into the next. */
    @Test
    void waterFromADrumFillsBuckets(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BasicMachineBlockEntity machine = place(site, site.center(), "canning_machine/lv");
            ChestBlockEntity chest = chestFor(site, machine);
            ItemStack drum = stack("drum/bronze", 1);
            ItemStack some = FluidContainers.fill(drum, new FluidStack(GTFluids.get("water"), 2500)).orElseThrow().container();
            machine.inventory().setStackInSlot(0, some);
            machine.inventory().setStackInSlot(1, new ItemStack(Items.BUCKET, 3));
            for (int i = 0; i < 300; i++) {
                site.insert(site.center(), Direction.WEST, EnergyType.ELECTRICITY, 32, 1);
                site.tick(machine);
            }
            assertEquals(1, chest.countItem(drum.getItem()));
            assertEquals(2, chest.countItem(Items.WATER_BUCKET));
            assertEquals(1, machine.inventory().getStackInSlot(1).getCount(), "There is not enough for the third");
        });
    }
}
