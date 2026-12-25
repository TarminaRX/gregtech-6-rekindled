package gregtech.machine.computer;

import gregtech.item.UsbData;
import gregtech.machine.sensor.SensorSite;
import gregtech.registry.GTComputers;
import gregtech.registry.GTTechnology;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class DataSwitchTest {
    private static final Direction SIDE = Direction.NORTH;

    private static UsbData map(int tier, int number) {
        CompoundTag content = new CompoundTag();
        content.putInt("map_id", number);
        return new UsbData(tier, UsbData.MAP, content);
    }

    private static ItemStack stick(int version) {
        return GTTechnology.get(32000 + version).toStack();
    }

    private static ItemStack drive(int version) {
        return GTTechnology.get(32020 + version).toStack();
    }

    private static DataSwitchBlockEntity place(SensorSite site, String path) {
        return site.site.place(site.site.center(), path, DataSwitchBlockEntity.class);
    }

    @Test
    void aUsbSwitchSelectsAStick(MinecraftServer server) {
        SensorSite.on(server, site -> {
            DataSwitchBlockEntity port = place(site, "usb_switch");
            port.inventory().setStackInSlot(0, map(1, 7).writeTo(stick(1)));
            port.inventory().setStackInSlot(3, map(3, 8).writeTo(stick(3)));
            assertEquals(map(1, 7), port.readUsb(SIDE, 1));
            assertNull(port.readUsb(SIDE, 3), "The stick is too old");
            port.adjust(3);
            assertEquals(3, port.setting());
            assertNull(port.readUsb(SIDE, 1), "The data is too new");
            assertEquals(map(3, 8), port.readUsb(SIDE, 3));
            port.adjust(4);
            assertNull(port.readUsb(SIDE, 1));
            assertFalse(port.writeUsb(SIDE, 1, map(1, 1)), "No stick");
        });
    }

    @Test
    void clickingWithAStickCopiesIt(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            for (String path : new String[] {"usb_switch", "hdd_switch"}) {
                DataSwitchBlockEntity port = place(site, path);
                boolean isDrive = path.startsWith("hdd");
                port.adjust(5);
                port.inventory().setStackInSlot(isDrive ? 0 : 5, isDrive ? drive(1) : stick(1));
                var player = site.player(map(1, 9).writeTo(stick(1)));
                assertTrue(site.use(player, pos, SIDE).consumesAction());
                assertEquals(map(1, 9), port.readUsb(SIDE, 1), path);
                assertEquals(1, player.getMainHandItem().getCount());
                site.use(site.player(map(3, 9).writeTo(stick(3))), pos, SIDE);
                assertEquals(map(1, 9), port.readUsb(SIDE, 1), "It does not fit on USB 1.0");
                site.use(site.player(stick(1)), pos, SIDE);
                assertNull(port.readUsb(SIDE, 1), "An empty stick deletes it");
                ItemStack medium = port.inventory().getStackInSlot(isDrive ? 0 : 5);
                assertTrue(ItemStack.isSameItemSameComponents(isDrive ? drive(1) : stick(1), medium), "It is like new");
            }
        });
    }

    @Test
    void aHardDriveHas16Places(MinecraftServer server) {
        SensorSite.on(server, site -> {
            DataSwitchBlockEntity port = place(site, "hdd_switch");
            port.inventory().setStackInSlot(0, drive(3));
            for (int place = 0; place < 16; place++) {
                port.adjust(place);
                assertTrue(port.writeUsb(SIDE, 1, map(1, place)));
            }
            var saved = port.saveWithoutMetadata(server.registryAccess());
            DataSwitchBlockEntity loaded = place(site, "hdd_switch");
            loaded.loadWithComponents(saved, server.registryAccess());
            assertEquals(15, loaded.setting());
            for (int place = 0; place < 16; place++) {
                loaded.adjust(place);
                assertEquals(map(1, place), loaded.readUsb(SIDE, 3));
            }
            assertEquals(16, UsbDrive.of(loaded.inventory().getStackInSlot(0)).files().size());
        });
    }

    @Test
    void pipesOnlyBringWhatFitsAndNothingGetsLost(MinecraftServer server) {
        SensorSite.on(server, site -> {
            BlockPos pos = site.site.center();
            place(site, "usb_switch");
            var items = site.site.level.getCapability(Capabilities.ItemHandler.BLOCK, pos, SIDE);
            assertEquals(16, items.getSlots());
            assertEquals(1, ItemHandlerHelper.insertItem(items, new ItemStack(Items.EGG), false).getCount());
            assertEquals(1, ItemHandlerHelper.insertItem(items, drive(1), false).getCount());
            assertEquals(4, ItemHandlerHelper.insertItem(items, stick(1).copyWithCount(20), false).getCount(), "One in each slot");
            assertEquals(1, items.extractItem(0, 64, false).getCount());
            var dropped = site.site.itemsDroppedBy(() -> site.site.level.destroyBlock(pos, true));
            assertEquals(15 + 1, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum(), "The switch and what was in it");
        });
    }

    @Test
    void itHasAScreen(MinecraftServer server) {
        SensorSite.on(server, site -> {
            DataSwitchBlockEntity port = place(site, "usb_switch");
            var player = site.player(ItemStack.EMPTY);
            player.getInventory().setItem(9, stick(1).copyWithCount(3));
            DataSwitchMenu menu = port.createMenu(1, player.getInventory(), player);
            assertEquals(16 + 36, menu.slots.size());
            for (int stick = 0; stick < 3; stick++) menu.quickMoveStack(player, 16);
            assertEquals(3, countSticks(port), "One in each slot");
            assertTrue(player.getInventory().getItem(9).isEmpty());
            menu.quickMoveStack(player, 0);
            assertEquals(2, countSticks(port));
            assertEquals(1, player.getInventory().countItem(stick(1).getItem()));
            assertEquals(GTComputers.DATA_SWITCH_MENU.get(), menu.getType());
        });
    }

    private static int countSticks(DataSwitchBlockEntity port) {
        int count = 0;
        for (int slot = 0; slot < port.inventory().getSlots(); slot++) count += port.inventory().getStackInSlot(slot).getCount();
        return count;
    }
}
