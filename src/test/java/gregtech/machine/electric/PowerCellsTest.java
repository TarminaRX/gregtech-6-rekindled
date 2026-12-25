package gregtech.machine.electric;

import gregtech.energy.EnergyType;
import gregtech.fluid.FluidContainers;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.electric.PowerCellType.Shape;
import gregtech.recipe.CannerRecipes;
import gregtech.recipe.MachineInputs;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPowerItems;
import gregtech.registry.GTTools;
import gregtech.registry.OldItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Power cells, ZPMs, crystal chargers and dechargers. */
@ExtendWith(EphemeralTestServerProvider.class)
class PowerCellsTest {
    private static final long HYDROGEN = 3_200_000;
    private static final long ZPM = 2_000_000_000_000L;

    private static PowerCellItem cell(String path) {
        return GTPowerItems.cells().filter(cell -> cell.getId().getPath().equals(path)).findFirst().orElseThrow().get();
    }

    private static BatteryItem crystal(String path) {
        return GTElectric.batteries().filter(battery -> battery.getId().getPath().equals(path)).findFirst().orElseThrow().get();
    }

    @Test
    void allOfThemExist(MinecraftServer server) {
        assertEquals(List.of("power_cell/empty", "power_cell/hydrogen", "aneutronic_fusion_cell/empty", "aneutronic_fusion_cell/helium_3", "zpm"),
                GTPowerItems.cells().map(cell -> cell.getId().getPath()).toList());
        assertEquals(10, GTPowerItems.crystalChargers().size());
        assertEquals(10, GTPowerItems.largeCrystalChargers().size());
        assertEquals(List.of("zpm_decharger/quantum", "zpm_decharger/electric"), GTPowerItems.dechargers().stream().map(block -> block.getId().getPath()).toList());
        assertEquals(Set.of(cell("zpm")), OldItems.find(OldItems.MACHINES, 14999));
        assertEquals(Set.of(cell("power_cell/hydrogen")), OldItems.find(OldItems.MACHINES, 14701));
    }

    @Test
    void newCellsAreFullAndNewZpmsAreEmpty(MinecraftServer server) {
        PowerCellItem hydrogen = cell("power_cell/hydrogen");
        ItemStack full = new ItemStack(hydrogen);
        assertEquals(HYDROGEN, hydrogen.stored(full));
        assertEquals(1, full.getMaxStackSize());
        assertEquals(15, hydrogen.charge(full));
        assertEquals(0, hydrogen.insert(hydrogen.withEnergy(1_000), EnergyType.ELECTRICITY, 32, 1, false), "Nothing charges it");
        assertEquals(1_024_000_000, cell("aneutronic_fusion_cell/helium_3").stored(new ItemStack(cell("aneutronic_fusion_cell/helium_3"))));
        PowerCellItem zpm = cell("zpm");
        assertEquals(0, zpm.stored(new ItemStack(zpm)));
        assertEquals(ZPM, zpm.stored(zpm.withEnergy(ZPM)));
        assertEquals(0, zpm.insert(new ItemStack(zpm), EnergyType.QUANTUM, 131_072, 1, false));
        assertEquals(16, new ItemStack(cell("power_cell/empty")).getMaxStackSize());
    }

    /** The original throws away what is too little for a packet, and the empty cell is another item. */
    @Test
    void anEmptyCellIsAnotherItem(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            PowerCellItem hydrogen = cell("power_cell/hydrogen");
            ItemStack stack = hydrogen.withEnergy(1_100);
            assertEquals(1, hydrogen.extract(stack, EnergyType.ELECTRICITY, 512, 1, false));
            assertEquals(588, hydrogen.stored(stack));
            assertEquals(stack, hydrogen.whatIsLeft(stack));
            assertEquals(1, hydrogen.extract(stack, EnergyType.ELECTRICITY, 512, 5, false));
            assertEquals(0, hydrogen.stored(stack));
            assertTrue(hydrogen.whatIsLeft(stack).is(cell("power_cell/empty")));
            assertEquals(0, hydrogen.extract(stack, EnergyType.ELECTRICITY, 32, 1, false));

            var player = site.player(ItemStack.EMPTY);
            player.getInventory().setItem(3, stack);
            player.getInventory().tick();
            assertTrue(player.getInventory().getItem(3).is(cell("power_cell/empty")));
            assertTrue(ItemStack.matches(new ItemStack(cell("power_cell/empty")), player.getInventory().getItem(3)));
            player.getInventory().clearContent();
        });
    }

    @Test
    void aPlacedCellKeepsWhatIsLeft(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var level = site.site().level;
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            for (ItemStack cell : List.of(new ItemStack(cell("power_cell/hydrogen")), cell("power_cell/hydrogen").withEnergy(600_000), cell("power_cell/hydrogen").withEnergy(0),
                    cell("zpm").withEnergy(ZPM), new ItemStack(cell("zpm")), new ItemStack(cell("power_cell/empty")))) {
                var player = site.player(cell.copy());
                assertFalse(ElectricSite.use(player, pos.below(), Direction.UP, new Vec3(0.5, 1, 0.5)).consumesAction());
                player.setShiftKeyDown(true);
                assertTrue(ElectricSite.use(player, pos.below(), Direction.UP, new Vec3(0.5, 1, 0.5)).consumesAction());
                PowerCellItem item = (PowerCellItem) cell.getItem();
                assertEquals(item.charge(cell), site.state(pos).getValue(PowerCellBlock.CHARGE));
                assertEquals(item.charge(cell), site.state(pos).getLightEmission(level, pos));
                List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> level.destroyBlock(pos, true));
                assertEquals(item.stored(cell), item.stored(dropped.getFirst().getItem()));
                assertTrue(ItemStack.matches(cell, dropped.getFirst().getItem()), cell + " became " + dropped.getFirst().getItem());
            }
        });
    }

    /** Everything that was in the cell comes out of the box, but for the last bit that the original throws away. */
    @Test
    void aBatteryBoxUsesUpAPowerCell(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var box = site.machine(pos, "battery_box/hv", Direction.EAST, BatteryBoxBlockEntity.class);
            var motor = site.machine(pos.east(), "motor/electric/hv", Direction.EAST, ElectricConverterBlockEntity.class);
            PowerCellItem hydrogen = cell("power_cell/hydrogen");
            long start = 400_100;
            box.inventory().setStackInSlot(0, hydrogen.withEnergy(start));
            site.tick(box);
            assertEquals(0, site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 512, 4), "It cannot be charged");
            long given = motor.process().energy();
            for (int tick = 0; tick < 1_200; tick++) {
                motor.process().clear();
                site.tick(box);
                given += motor.process().energy();
                assertTrue(motor.process().energy() <= 512, "One cell gives one ampere");
            }
            assertTrue(box.inventory().getStackInSlot(0).is(cell("power_cell/empty")));
            assertEquals(start - start % 512, given + box.process().energy());
            assertTrue(box.process().energy() < 512, "It does not keep the last energy to itself");
        });
    }

    @Test
    void aDechargerEmptiesAZpm(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            for (boolean isElectric : new boolean[] {false, true}) {
                BlockPos pos = site.center();
                var box = site.machine(pos, isElectric ? "zpm_decharger/electric" : "zpm_decharger/quantum", Direction.EAST, BatteryBoxBlockEntity.class);
                var next = isElectric ? site.machine(pos.east(), "battery_box/zpm", Direction.EAST, BatteryBoxBlockEntity.class) : null;
                BatteryItem battery = crystal("battery/lead_acid/lv");
                PowerCellItem zpm = cell("zpm");
                var hopper = box.automationAccess(Direction.UP);
                assertEquals(1, hopper.insertItem(0, new ItemStack(battery), false).getCount(), "Only ZPMs");
                assertTrue(hopper.insertItem(0, zpm.withEnergy(ZPM), false).isEmpty());
                assertEquals(isElectric, ((BatteryBoxBlock) site.state(pos).getBlock()).hasTerminal(site.state(pos), Direction.EAST));
                assertFalse(((BatteryBoxBlock) site.state(pos).getBlock()).hasTerminal(site.state(pos), Direction.WEST));
                for (int tick = 0; tick < 100; tick++) site.tick(box);
                long left = zpm.stored(box.inventory().getStackInSlot(0));
                assertTrue(left < ZPM);
                assertEquals(ZPM, left + box.process().energy(), "Nobody takes it, so nothing is lost");
                assertTrue(site.state(pos).getValue(ZpmDechargerBlock.LOADED));
                assertEquals(Activity.SOMETIMES, site.state(pos).getValue(BatteryBoxBlock.ACTIVITY));
                assertEquals(0, site.insert(pos, Direction.WEST, EnergyType.QUANTUM, 131_072, 4), "Nothing charges a ZPM");
                if (next != null) assertEquals(0, next.process().energy());
                BatteryBoxMenu menu = new BatteryBoxMenu(1, site.player(ItemStack.EMPTY).getInventory(), box);
                assertEquals(37, menu.slots.size());
                assertFalse(menu.slots.getFirst().mayPlace(new ItemStack(battery)));
                assertTrue(menu.slots.getFirst().mayPlace(new ItemStack(zpm)));
                assertEquals(80, menu.slots.getFirst().x);
                assertEquals(35, menu.slots.getFirst().y);
            }
        });
    }

    @Test
    void electricityComesOutOfAZpm(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var box = site.machine(pos, "zpm_decharger/electric", Direction.EAST, BatteryBoxBlockEntity.class);
            var line = site.machine(pos.east(), "transformer/electric/luv_zpm", Direction.WEST, ElectricConverterBlockEntity.class);
            PowerCellItem zpm = cell("zpm");
            box.inventory().setStackInSlot(0, zpm.withEnergy(ZPM));
            long given = 0;
            for (int tick = 0; tick < 100; tick++) {
                site.tick(box);
                given += line.process().energy();
                line.process().load(0, false);
            }
            assertTrue(given >= 80 * 131_072L, given + " EU");
            assertEquals(ZPM, given + box.process().energy() + zpm.stored(box.inventory().getStackInSlot(0)));
        });
    }

    /** A crystal is filled with light and gives it back, and a wire attaches to both sides. */
    @Test
    void aCrystalChargerWorksWithLight(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            var charger = site.machine(pos, "crystal_charger/t1", Direction.EAST, BatteryBoxBlockEntity.class);
            site.build("laser_fiber_wire", pos, Direction.EAST);
            assertTrue(site.isConnected(pos.east(), Direction.WEST));
            site.build("laser_fiber_wire", pos, Direction.WEST);
            assertTrue(site.isConnected(pos.west(), Direction.EAST), "Also while it is empty");
            site.site().level.removeBlock(pos.west(), false);
            site.wire(pos.above(), "wire_gt01/tin");
            site.use(GTTools.WIRE_CUTTER.get(), pos.above(), Direction.DOWN);
            assertFalse(site.isConnected(pos.above(), Direction.DOWN), "It has nothing to do with electricity");
            site.site().level.removeBlock(pos.east(), false);
            var absorber = site.machine(pos.east(), "laser_absorber/lv", Direction.EAST, ElectricConverterBlockEntity.class);

            BatteryItem crystal = crystal("battery/red_energium_crystal/t1");
            var hopper = charger.automationAccess(Direction.UP);
            assertEquals(1, hopper.insertItem(0, new ItemStack(crystal("battery/lead_acid/lv")), false).getCount(), "Only for light");
            assertTrue(hopper.insertItem(0, new ItemStack(crystal), false).isEmpty());
            absorber.process().load(64, false);
            long taken = 0;
            for (int tick = 0; tick < 1_000; tick++) {
                assertEquals(0, site.insert(pos, Direction.WEST, EnergyType.ELECTRICITY, 32, 1));
                taken += 32 * site.insert(pos, Direction.WEST, EnergyType.LIGHT, 32, 2);
                site.tick(charger);
            }
            long stored = crystal.stored(charger.inventory().getStackInSlot(0));
            assertTrue(stored > 0);
            assertEquals(taken, stored + charger.process().energy());
            long given = 0;
            for (int tick = 0; tick < 100; tick++) {
                absorber.process().clear();
                site.tick(charger);
                given += absorber.process().energy();
            }
            assertEquals(100 * 32, given);
            assertEquals(taken, given + crystal.stored(charger.inventory().getStackInSlot(0)) + charger.process().energy());
            charger.switchOn(false);
            absorber.process().clear();
            site.tick(charger);
            assertEquals(0, absorber.process().energy());
        });
    }

    @Test
    void aCanningMachineFillsAndEmptiesThem(MinecraftServer server) {
        ItemStack empty = new ItemStack(cell("power_cell/empty"), 3);
        FluidStack gas = new FluidStack(GTFluids.get("hydrogen"), 200_000);
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(empty), List.of(gas.copyWithAmount(199_999)))).isEmpty());
        var filling = CannerRecipes.CANNER.find(null, new MachineInputs(List.of(empty), List.of(gas))).orElseThrow();
        assertEquals(HYDROGEN, cell("power_cell/hydrogen").stored(filling.outputs().getFirst().item()));
        assertEquals(1, filling.inputs().getFirst().usedCount());
        assertEquals(256, filling.duration());
        for (long left : new long[] {HYDROGEN, HYDROGEN / 2, 0}) {
            ItemStack used = cell("power_cell/hydrogen").withEnergy(left);
            assertTrue(CannerRecipes.CANNER.accepts(null, used));
            var emptying = CannerRecipes.CANNER.find(null, new MachineInputs(List.of(used), List.of(FluidStack.EMPTY))).orElseThrow();
            assertTrue(emptying.inputs().getFirst().isIn(used));
            assertTrue(ItemStack.matches(new ItemStack(cell("power_cell/empty")), emptying.outputs().getFirst().item()));
            assertTrue(emptying.fluidOutputs().isEmpty(), "The gas is gone");
            assertEquals(256, emptying.duration());
            assertEquals(16, emptying.energyPerTick());
        }
        assertTrue(FluidContainers.contentsOf(new ItemStack(cell("power_cell/hydrogen"))).isEmpty());
        assertTrue(CannerRecipes.CANNER.find(null, new MachineInputs(List.of(new ItemStack(cell("aneutronic_fusion_cell/empty"))),
                List.of(new FluidStack(GTFluids.get("helium3"), 200_000)))).orElseThrow().outputs().getFirst().item().is(cell("aneutronic_fusion_cell/helium_3")));
    }

    /** A canning machine in the world, with a cell that is only half full. */
    @Test
    void aHalfEmptyCellGoesThroughAMachine(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            var machine = site.site().place(site.center(), "canning_machine/lv", BasicMachineBlockEntity.class);
            // Its right, where it puts what it has done.
            site.site().level.setBlockAndUpdate(site.center().west(), Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) site.site().level.getBlockEntity(site.center().west());
            machine.inventory().setStackInSlot(0, cell("power_cell/hydrogen").withEnergy(1_000_000));
            for (int tick = 0; tick < 300; tick++) {
                site.insert(site.center(), Direction.SOUTH, EnergyType.ELECTRICITY, 32, 1);
                site.tick(machine);
            }
            assertTrue(machine.inventory().getStackInSlot(0).isEmpty());
            assertEquals(1, chest.countItem(GTPowerItems.empty(Shape.POWER_CELL)));
            assertTrue(cell("power_cell/empty").components().get(GTDataComponents.STORED_ENERGY.get()) == null);
        });
    }
}
