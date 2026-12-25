package gregtech.machine.electric;

import gregtech.GregTech;
import gregtech.item.UsbData;
import gregtech.machine.MachineBlock;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.registry.GTElectric;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A battery box drives a visual scanner and a printer over the same cable, tick by tick. */
@ExtendWith(EphemeralTestServerProvider.class)
class ScannerMachinesTest {
    private static final int BATTERIES = 4;
    private static final int LONGEST_WAIT = 2_000;
    /** Far enough apart that neither takes what the other one made. */
    private static final int DISTANCE = 3;
    /** 512 ticks at 16 EU, for scanning a book and for printing one. */
    private static final int ENERGY = 512 * 16;

    private record Office(ElectricSite site, BatteryBoxBlockEntity box, BasicMachineBlockEntity scanner, BasicMachineBlockEntity printer,
                          ChestBlockEntity scans, ChestBlockEntity prints, BatteryItem battery) {
        static Office build(ElectricSite site) {
            BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/lv", Direction.EAST, BatteryBoxBlockEntity.class);
            BatteryItem battery = GTElectric.batteries().filter(item -> item.getId().getPath().equals("battery/lead_acid/lv")).findFirst().orElseThrow().get();
            // The printer takes up to three packets per tick, even if it has nothing to do. The scanner gets the last one.
            for (int slot = 0; slot < BATTERIES; slot++) box.inventory().setStackInSlot(slot, battery.withEnergy(battery.capacity()));
            BlockPos first = site.center().east();
            BlockPos last = first.south(DISTANCE);
            BasicMachineBlockEntity scanner = place(site, first.east(), "visual_scanner/lv");
            BasicMachineBlockEntity printer = place(site, last.east(), "printer/lv");
            site.wire(first, "cable_gt04/tin", Direction.WEST, Direction.EAST, Direction.SOUTH);
            for (int i = 1; i < DISTANCE; i++) site.wire(first.south(i), "cable_gt04/tin", Direction.NORTH, Direction.SOUTH);
            site.wire(last, "cable_gt04/tin", Direction.NORTH, Direction.EAST);
            return new Office(site, box, scanner, printer, chest(site, scanner), chest(site, printer), battery);
        }

        /** One that looks to the east. */
        private static BasicMachineBlockEntity place(ElectricSite site, BlockPos pos, String id) {
            BlockState state = BuiltInRegistries.BLOCK.getOptional(GregTech.id(id)).orElseThrow().defaultBlockState();
            site.site().level.setBlockAndUpdate(pos, state.setValue(MachineBlock.FACING, Direction.EAST));
            return (BasicMachineBlockEntity) site.site().level.getBlockEntity(pos);
        }

        /** They push what they have done out to their right, which is north here. */
        private static ChestBlockEntity chest(ElectricSite site, BasicMachineBlockEntity machine) {
            BlockPos pos = machine.getBlockPos().north();
            site.site().level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
            return (ChestBlockEntity) site.site().level.getBlockEntity(pos);
        }

        long stored() {
            long stored = box.process().energy();
            for (int slot = 0; slot < BATTERIES; slot++) stored += battery.stored(box.inventory().getStackInSlot(slot));
            return stored;
        }

        /** Lets one of them work until there are this many stacks in its chest. */
        int runUntil(BasicMachineBlockEntity machine, ChestBlockEntity chest, int stacks) {
            int ticks = 0;
            while (stacksIn(chest) < stacks) {
                site.tick(box, scanner, printer);
                assertTrue(++ticks < LONGEST_WAIT, machine.process().state() + " " + machine.inputs() + " " + machine.activity());
            }
            return ticks;
        }

        private static int stacksIn(ChestBlockEntity chest) {
            int stacks = 0;
            for (int slot = 0; slot < chest.getContainerSize(); slot++) if (!chest.getItem(slot).isEmpty()) stacks++;
            return stacks;
        }

        /** Takes the only stack of this item out of a chest. */
        private static ItemStack take(ChestBlockEntity chest, ItemLike item) {
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                if (chest.getItem(slot).is(item.asItem())) return chest.removeItemNoUpdate(slot);
            }
            throw new AssertionError("No " + item.asItem());
        }

        ItemStack scan(ItemStack scanned, ItemStack stick) {
            scanner.inventory().setStackInSlot(0, scanned.copy());
            scanner.inventory().setStackInSlot(1, stick);
            int ticks = runUntil(scanner, scans, 2);
            GregTech.LOGGER.info("Scanning {} took {} ticks", scanned, ticks);
            // The most that a machine for LV takes in a tick is 64 EU.
            assertTrue(ticks >= ENERGY / 64, ticks + " ticks");
            assertTrue(ItemStack.matches(scanned, take(scans, scanned.getItem())), "The book comes back");
            assertEquals(0, scanner.inputs().items().stream().filter(item -> !item.isEmpty()).count());
            return take(scans, stick.getItem());
        }
    }

    private static ItemStack book() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("On Steam"), "Somebody", 0,
                List.of(Filterable.passThrough(Component.literal("It is hot.")), Filterable.passThrough(Component.literal("Do not touch it."))), true));
        return book;
    }

    @Test
    void aBookIsCopiedFromPaperToStickToPaper(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Office office = Office.build(site);
            var ink = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, office.printer.getBlockPos(), Direction.UP);
            assertEquals(200, ink.fill(new FluidStack(GTFluids.get("dye.chemical.black"), 200), FluidAction.EXECUTE));
            assertEquals(0, ink.fill(new FluidStack(GTFluids.get("dye.chemical.red"), 200), FluidAction.EXECUTE));
            long before = office.stored();

            ItemStack stick = office.scan(book(), GTTechnology.get(32001).toStack());
            assertTrue(UsbData.of(stick, UsbData.BOOK).isPresent());

            office.printer.inventory().setStackInSlot(0, new ItemStack(Items.PAPER, 8));
            office.printer.inventory().setStackInSlot(1, stick);
            office.runUntil(office.printer, office.prints, 1);
            // The second copy joins the first. For a third one there is neither enough paper nor ink.
            for (int i = 0; i < 2 * ENERGY / 16; i++) site.tick(office.box, office.scanner, office.printer);
            ItemStack copies = Office.take(office.prints, GTPaper.PRINTED_PAGES);
            assertEquals(2, copies.getCount());
            assertEquals(book().get(DataComponents.WRITTEN_BOOK_CONTENT), copies.get(DataComponents.WRITTEN_BOOK_CONTENT));
            assertEquals(2, office.printer.inventory().getStackInSlot(0).getCount());
            assertTrue(ItemStack.matches(stick, office.printer.inventory().getStackInSlot(1)), "The stick stays");
            assertEquals(200 - 2 * 72, office.printer.inputs().fluids().getFirst().getAmount());

            // A copy is as good as the original.
            ItemStack again = office.scan(copies.copyWithCount(1), GTTechnology.get(32004).toStack());
            assertEquals(UsbData.of(stick), UsbData.of(again));
            long used = before - office.stored();
            assertTrue(used >= 4L * ENERGY, used + " EU");
        });
    }

    /** A printer waits for the last colour of a picture. */
    @Test
    void aMapNeedsFourColors(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            Office office = Office.build(site);
            ItemStack map = new ItemStack(Items.FILLED_MAP);
            map.set(DataComponents.MAP_ID, new MapId(7));
            office.scanner.inventory().setStackInSlot(0, map.copy());
            office.scanner.inventory().setStackInSlot(1, GTTechnology.get(32002).toStack());
            office.runUntil(office.scanner, office.scans, 2);
            office.printer.inventory().setStackInSlot(0, Office.take(office.scans, GTTechnology.get(32002)));
            office.printer.inventory().setStackInSlot(1, new ItemStack(Items.MAP));
            var ink = site.site().level.getCapability(Capabilities.FluidHandler.BLOCK, office.printer.getBlockPos(), Direction.UP);
            for (String color : List.of("black", "cyan", "magenta")) ink.fill(new FluidStack(GTFluids.get("dye.chemical." + color), 16), FluidAction.EXECUTE);
            for (int i = 0; i < 100; i++) site.tick(office.box, office.scanner, office.printer);
            assertTrue(office.prints.isEmpty());
            ink.fill(new FluidStack(GTFluids.get("dye.chemical.yellow"), 16), FluidAction.EXECUTE);
            office.runUntil(office.printer, office.prints, 1);
            assertTrue(ItemStack.matches(map, Office.take(office.prints, Items.FILLED_MAP)));
            assertTrue(office.printer.inputs().fluids().stream().allMatch(FluidStack::isEmpty));
        });
    }
}
