package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.energy.EnergyType;
import gregtech.item.UsbData;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTMachines;
import gregtech.registry.GTSelectorTags;
import gregtech.registry.GTTechnology;
import gregtech.registry.MaterialItemLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs machines that make graphene and matter in the world, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class FabricatorMachinesTest {
    /** One that looks to the east, so that its energy comes from the west. */
    private static BasicMachineBlockEntity place(ElectricSite site, BlockPos pos, String id) {
        Block block = BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow();
        site.site().level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
    }

    /** They push what they have made out to their right, which is north here. */
    private static ChestBlockEntity chestFor(ElectricSite site, BasicMachineBlockEntity machine) {
        BlockPos pos = machine.getBlockPos().north();
        site.site().level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site().level.getBlockEntity(pos);
    }

    private static ItemStack stack(String form, String material, int count) {
        return MaterialItemLookup.stack(form, MaterialCatalog.get().material(material), count);
    }

    @Test
    void theirBackTakesEnergy(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (String id : List.of("nanoscale_fabricator", "matter_fabricator", "matter_replicator", "molecular_scanner")) {
                String first = GTMachines.basicMachines(id).getFirst().getId().getPath();
                place(site, site.center(), first);
                for (Direction side : Direction.values()) {
                    if (side == Direction.WEST) assertNotNull(site.receiver(site.center(), side), first);
                    else assertNull(site.receiver(site.center(), side), first + " " + side);
                }
            }
        });
    }

    @Test
    void aBatteryBoxMakesGraphene(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/lv", Direction.EAST, BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            box.inventory().setStackInSlot(0, battery.withEnergy(battery.capacity()));
            BasicMachineBlockEntity fabricator = place(site, site.center().east(), "nanoscale_fabricator/lv");
            fabricator.inventory().setStackInSlot(0, GTSelectorTags.all().get(1).toStack());
            fabricator.inventory().setStackInSlot(1, stack("dust", "Carbon", 2));
            ChestBlockEntity chest = chestFor(site, fabricator);
            Item plate = stack("plate", "Graphene", 1).getItem();
            int firstDone = 0;
            int ticks = 0;
            while (chest.countItem(plate) < 2) {
                assertTrue(ticks++ < 1_000, "Nothing is made: " + fabricator.process().state());
                site.tick(box, fabricator);
                if (firstDone == 0 && chest.countItem(plate) == 1) firstDone = ticks;
            }
            // 256 ticks at 16 EU, from a single battery that gives 32 EU.
            assertEquals(128, ticks - firstDone, 1);
            // Once per second, the box takes energy out of its batteries.
            assertTrue(firstDone >= 128 && firstDone <= 128 + 20 + 1, "The first took " + firstDone);
            assertTrue(fabricator.inventory().getStackInSlot(1).isEmpty());
            assertEquals(1, fabricator.inventory().getStackInSlot(0).getCount(), "The tag stays");
        });
    }

    @Test
    void energizersTurnLightFromBehindIntoQuantumEnergy(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var tiers = GTElectric.converters(ConverterKind.QUANTUM_ENERGIZER);
            assertEquals(List.of("t1", "t2", "t3", "t4", "t5"), tiers.stream().map(tier -> tier.getId().getPath().substring("quantum_energizer/".length())).toList());
            assertEquals(List.of(32L, 128L, 512L, 2048L, 8192L), tiers.stream().map(tier -> tier.get().createProcess().input().recommended()).toList());
            assertEquals(List.of(16L, 64L, 256L, 1024L, 4096L), tiers.stream().map(tier -> tier.get().createProcess().output().recommended()).toList());
            site.machine(site.center(), "quantum_energizer/t1", Direction.EAST, ElectricConverterBlockEntity.class);
            for (Direction side : Direction.values()) {
                if (side == Direction.WEST) assertNotNull(site.receiver(site.center(), side));
                else assertNull(site.receiver(site.center(), side), side.toString());
            }
            assertEquals(0, site.insert(site.center(), Direction.WEST, EnergyType.ELECTRICITY, 32, 1), "Only light");
            assertEquals(1, site.insert(site.center(), Direction.WEST, EnergyType.LIGHT, 32, 1));
        });
    }

    /** From west to east: a laser, an energizer that stands in its beam, and a machine that shows them its back. */
    private record Line(ElectricSite site, ElectricConverterBlockEntity laser, ElectricConverterBlockEntity energizer, BasicMachineBlockEntity machine) {
        static Line build(ElectricSite site, String laser, String energizer, String machine) {
            BlockPos pos = site.center();
            return new Line(site, site.machine(pos.west(), laser, Direction.EAST, ElectricConverterBlockEntity.class),
                    site.machine(pos, energizer, Direction.EAST, ElectricConverterBlockEntity.class), place(site, pos.east(), machine));
        }

        /** Each packet of electricity gives a packet of half its size as light, and that one again half as much. */
        void tick(long voltage) {
            assertEquals(1, site.insert(laser.getBlockPos(), Direction.WEST, EnergyType.ELECTRICITY, voltage, 1));
            site.tick(laser, energizer, machine);
        }

        int run(long voltage, int limit, BooleanSupplier isDone) {
            int ticks = 0;
            while (!isDone.getAsBoolean()) {
                assertTrue(ticks++ < limit, () -> "Nothing happens: " + machine.process().state() + " " + machine.inputs()
                        + ", laser " + laser.process().energy() + ", energizer " + energizer.process().energy());
                tick(voltage);
            }
            return ticks;
        }
    }

    @Test
    void electricityTurnsHydrogenIntoMatter(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            // 8192 EU become 4096 LU, and those 2048 QU in the energizer of the tier below.
            Line line = Line.build(site, "laser/electric/iv", "quantum_energizer/t4", "matter_fabricator/t4");
            var tank = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, line.machine.getBlockPos(), Direction.UP);
            assertEquals(2000, tank.fill(new FluidStack(GTFluids.get("hydrogen"), 2000), FluidAction.EXECUTE));
            int first = line.run(8192, 200, () -> charged(line.machine) == 1);
            int second = line.run(8192, 200, () -> charged(line.machine) == 2);
            // One proton takes 131,072 QU, and the fourth tier has an efficiency of 87.5%.
            assertEquals(131_072 / 0.875 / 2048, second, 1);
            assertEquals(second, first, 3);
            assertEquals(List.of(), line.machine.inputs().fluids().stream().filter(fluid -> !fluid.isEmpty()).toList());
        });
    }

    private static int charged(BasicMachineBlockEntity fabricator) {
        var access = fabricator.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, fabricator.getBlockPos(), Direction.NORTH);
        return IntStream.range(0, access.getTanks()).mapToObj(access::getFluidInTank)
                .filter(fluid -> fluid.is(GTFluids.get("chargedmatter"))).mapToInt(FluidStack::getAmount).sum();
    }

    @Test
    void whatWasScannedCanBeReplicated(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Line scanning = Line.build(site, "laser/electric/ev", "quantum_energizer/t3", GTMachines.basicMachines("molecular_scanner").getFirst().getId().getPath());
            BasicMachineBlockEntity scanner = scanning.machine;
            ChestBlockEntity scans = chestFor(site, scanner);
            Item usb = GTTechnology.get(32003).get();
            scanner.inventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 3));
            scanner.inventory().setStackInSlot(1, GTTechnology.get(32003).toStack());
            // 56 protons and neutrons for 512 ticks each at 512 QU.
            assertEquals(56 * 512, scanning.run(2048, 30_000, () -> scans.countItem(usb) == 1), 3);
            assertEquals(2, scanner.inventory().getStackInSlot(0).getCount());
            assertTrue(scanner.inventory().getStackInSlot(1).isEmpty());
            ItemStack stick = scans.getItem(0).copy();
            assertEquals("Iron", UsbData.of(stick, UsbData.MATERIAL).orElseThrow().getString("material"));

            Line replicating = Line.build(site, "laser/electric/lv", "quantum_energizer/t1", "matter_replicator/t1");
            BasicMachineBlockEntity replicator = replicating.machine;
            replicator.inventory().setStackInSlot(0, stick);
            var tank = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, replicator.getBlockPos(), Direction.UP);
            for (String matter : List.of("neutralmatter", "chargedmatter")) {
                assertEquals(60, tank.fill(new FluidStack(GTFluids.get(matter), 60), FluidAction.EXECUTE), matter);
            }
            ChestBlockEntity chest = chestFor(site, replicator);
            // 56 times 256 QU, and the first tier wastes half. 64 V give 32 LU and those 16 QU.
            int first = replicating.run(64, 2_000, () -> chest.countItem(Items.IRON_INGOT) == 1);
            int second = replicating.run(64, 2_000, () -> chest.countItem(Items.IRON_INGOT) == 2);
            assertEquals(56 * 256 / 0.5 / 16, second, 1);
            assertEquals(second, first, 3);
            assertTrue(ItemStack.matches(stick, replicator.inventory().getStackInSlot(0)), "The stick stays as it is");
            // Two times 30 neutrons and 26 protons.
            assertEquals(List.of(8), replicator.inputs().fluids().stream().map(FluidStack::getAmount).filter(amount -> amount > 0).toList());
        });
    }
}
