package gregtech.machine.computer;

import gregtech.item.CanvasPicture;
import gregtech.item.UsbData;
import gregtech.machine.basic.BasicMachineBlockEntity;
import gregtech.machine.sensor.SensorSite;
import gregtech.recipe.AutocrafterRecipesTest;
import gregtech.recipe.MachineRecipe;
import gregtech.registry.GTFluids;
import gregtech.registry.GTPaper;
import gregtech.registry.GTTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Machines work from what a switch next to them has selected. */
@ExtendWith(EphemeralTestServerProvider.class)
class UsbCablesTest {
    private static final int PLAN_SLOT = 9 + 12;

    private static ItemStack cable(int version) {
        return GTTechnology.get(32010 + version).toStack();
    }

    /** Machines push what they have done out to their right, which is in the west. */
    private static ChestBlockEntity chestFor(SensorSite site) {
        BlockPos pos = site.site.center().west();
        site.site.level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        return (ChestBlockEntity) site.site.level.getBlockEntity(pos);
    }

    private static void run(SensorSite site, BasicMachineBlockEntity machine, long size, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            machine.process().insert(size, 1, false);
            site.site.tick(1, machine);
        }
    }

    @Test
    void anAutocrafterReadsThePlanFromASwitch(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            BasicMachineBlockEntity machine = site.site.place(pos, "autocrafter/lv", BasicMachineBlockEntity.class);
            ChestBlockEntity chest = chestFor(site);
            DataSwitchBlockEntity port = site.site.place(pos.above(), "usb_switch", DataSwitchBlockEntity.class);
            Item honey = Items.HONEY_BOTTLE;
            port.inventory().setStackInSlot(2, AutocrafterRecipesTest.planFor(site.site.level, honey, honey, Items.AIR, honey, honey));
            machine.inventory().setStackInSlot(0, new ItemStack(honey, 4));
            machine.inventory().setStackInSlot(PLAN_SLOT, cable(1));
            run(site, machine, 32, 60);
            assertEquals(4, machine.inventory().getStackInSlot(0).getCount(), "Another place is selected");
            port.adjust(2);
            run(site, machine, 32, 1_200);
            assertTrue(machine.inventory().getStackInSlot(0).isEmpty());
            assertEquals(1, chest.countItem(Items.HONEY_BLOCK), () -> describe(machine));
            assertEquals(4, chest.countItem(Items.GLASS_BOTTLE));
            assertTrue(ItemStack.matches(cable(1), machine.inventory().getStackInSlot(PLAN_SLOT)), "The cable stays, without any data");
        });
    }

    @Test
    void aPrinterKeepsTheCable(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            BasicMachineBlockEntity printer = site.site.place(pos, "printer/lv", BasicMachineBlockEntity.class);
            ChestBlockEntity chest = chestFor(site);
            DataSwitchBlockEntity port = site.site.place(pos.above(), "hdd_switch", DataSwitchBlockEntity.class);
            port.inventory().setStackInSlot(0, GTTechnology.get(32021).toStack());
            UsbData picture = new UsbData(1, UsbData.CANVAS, CanvasPicture.write(Blocks.STONE.defaultBlockState()));
            assertTrue(port.writeUsb(Direction.DOWN, 1, picture));
            printer.inventory().setStackInSlot(0, cable(1));
            printer.inventory().setStackInSlot(1, new ItemStack(GTPaper.canvas(DyeColor.WHITE), 2));
            for (String color : new String[] {"black", "cyan", "magenta", "yellow"}) {
                assertEquals(16, printer.fluidAccess(null).fill(new FluidStack(GTFluids.get("dye.chemical." + color), 16), FluidAction.EXECUTE));
            }
            run(site, printer, 32, 200);
            assertEquals(1, printer.inventory().getStackInSlot(1).getCount());
            assertTrue(ItemStack.matches(cable(1), printer.inventory().getStackInSlot(0)));
            assertEquals(Optional.of(picture), UsbData.of(chest.getItem(0)), () -> describe(printer));
        });
    }

    @Test
    void aReplicatorNeedsUsb3(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            BasicMachineBlockEntity replicator = site.site.place(pos, "matter_replicator/t1", BasicMachineBlockEntity.class);
            DataSwitchBlockEntity port = site.site.place(pos.above(), "usb_switch", DataSwitchBlockEntity.class);
            CompoundTag content = new CompoundTag();
            content.putString("material", "Iron");
            port.inventory().setStackInSlot(0, new UsbData(3, UsbData.MATERIAL, content).writeTo(GTTechnology.get(32003).toStack()));
            for (String matter : new String[] {"neutralmatter", "chargedmatter"}) {
                replicator.fluidAccess(null).fill(new FluidStack(GTFluids.get(matter), 1_000), FluidAction.EXECUTE);
            }
            replicator.inventory().setStackInSlot(0, cable(1));
            assertFalse(find(replicator).isPresent(), "USB 1.0 is too slow");
            replicator.inventory().setStackInSlot(0, cable(3));
            assertTrue(find(replicator).isPresent());
        });
    }

    private static String describe(BasicMachineBlockEntity machine) {
        StringBuilder text = new StringBuilder(machine.process().state() + " " + machine.activity());
        for (int slot = 0; slot < machine.inventory().getSlots(); slot++) text.append(' ').append(machine.inventory().getStackInSlot(slot));
        return text.toString();
    }

    private static Optional<MachineRecipe> find(BasicMachineBlockEntity machine) {
        return machine.usualRecipe(machine.inputs());
    }
}
