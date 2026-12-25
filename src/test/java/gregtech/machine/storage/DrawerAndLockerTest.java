package gregtech.machine.storage;

import gregtech.energy.EnergyReceiver;
import gregtech.energy.EnergyType;
import gregtech.energy.GTCapabilities;
import gregtech.machine.electric.BatteryItem;
import gregtech.registry.GTElectric;
import gregtech.registry.GTTools;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class DrawerAndLockerTest {
    @Test
    void theDrawerBehindTheHandleOpens(MinecraftServer server) {
        StorageSite.on(server, site -> {
            DrawerBlockEntity drawers = site.place(site.center(), "drawer/bronze", DrawerBlockEntity.class);
            for (int drawer = 0; drawer < 4; drawer++) drawers.inventory().setStackInSlot(36 * drawer, new ItemStack(Items.APPLE, drawer + 1));
            // Seen from the north, east is on the left.
            Map<Vec3, Integer> places = Map.of(new Vec3(0.8, 0.8, 0), 1, new Vec3(0.2, 0.8, 0), 2, new Vec3(0.8, 0.2, 0), 3, new Vec3(0.2, 0.2, 0), 4);
            places.forEach((where, apples) -> {
                ServerPlayer player = site.player();
                site.click(player, site.center(), Direction.NORTH, where);
                assertEquals(36 + 36, player.containerMenu.slots.size());
                assertEquals(apples, player.containerMenu.getSlot(0).getItem().getCount());
            });
            ServerPlayer player = site.player();
            site.click(player, Direction.EAST);
            assertFalse(StorageSite.hasMenu(player));
            assertEquals(1, DrawerBlock.drawerAt(Direction.UP, new Vec3(0.9, 1, 0.1)));
            assertEquals(1, DrawerBlock.drawerAt(Direction.DOWN, new Vec3(0.9, 0, 0.9)));
            assertEquals(2, DrawerBlock.drawerAt(Direction.WEST, new Vec3(0, 0.1, 0.1)));
            assertEquals(2, DrawerBlock.drawerAt(Direction.EAST, new Vec3(1, 0.1, 0.9)));
        });
    }

    /** Which drawers pipes find on a side. */
    private static Set<Integer> reach(StorageSite site, Direction side) {
        IItemHandler items = site.items(site.center(), side);
        Set<Integer> drawers = new TreeSet<>();
        for (int slot = 0; slot < items.getSlots(); slot++) if (!items.getStackInSlot(slot).isEmpty()) drawers.add(items.getStackInSlot(slot).getCount() - 1);
        return drawers;
    }

    @Test
    void aMonkeyWrenchLimitsPipesToTheirSide(MinecraftServer server) {
        StorageSite.on(server, site -> {
            DrawerBlockEntity drawers = site.place(site.center(), "drawer/bronze", DrawerBlockEntity.class);
            for (int drawer = 0; drawer < 4; drawer++) drawers.inventory().setStackInSlot(36 * drawer + 7, new ItemStack(Items.APPLE, drawer + 1));
            for (Direction side : Direction.values()) assertEquals(Set.of(0, 1, 2, 3), reach(site, side));

            site.click(site.player(StorageSite.tool(GTTools.MONKEY_WRENCH.get())), Direction.EAST);
            assertEquals(List.of("message.gregtech.container.access.sided"), site.messages());
            site.reload(drawers);
            assertEquals(Set.of(0, 1), reach(site, Direction.UP));
            assertEquals(Set.of(2, 3), reach(site, Direction.DOWN));
            assertEquals(Set.of(0, 2), reach(site, Direction.EAST));
            assertEquals(Set.of(1, 3), reach(site, Direction.WEST));
            assertEquals(Set.of(0, 1, 2, 3), reach(site, Direction.NORTH));
            assertEquals(Set.of(0, 1, 2, 3), reach(site, Direction.SOUTH));

            // What goes in there comes out again, once.
            ItemStack rest = ItemHandlerHelper.insertItem(site.items(site.center(), Direction.UP), new ItemStack(Items.STONE, 64), false);
            assertTrue(rest.isEmpty());
            List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.site().level.removeBlock(site.center(), false));
            assertEquals(64 + 10, dropped.stream().mapToInt(item -> item.getItem().getCount()).sum());
        });
    }

    @Test
    void aLockerSwapsArmor(MinecraftServer server) {
        StorageSite.on(server, site -> {
            LockerBlockEntity locker = site.place(site.center(), "locker/bronze", LockerBlockEntity.class);
            ServerPlayer player = site.player();
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
            locker.inventory().setStackInSlot(0, new ItemStack(Items.GOLDEN_BOOTS));
            locker.inventory().setStackInSlot(2, new ItemStack(Items.ELYTRA));

            site.click(player, Direction.SOUTH);
            assertTrue(player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS));
            site.click(player, Direction.NORTH);
            assertTrue(player.getItemBySlot(EquipmentSlot.FEET).is(Items.GOLDEN_BOOTS));
            assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA));
            assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
            assertTrue(locker.inventory().getStackInSlot(0).is(Items.IRON_BOOTS));
            assertTrue(locker.inventory().getStackInSlot(2).isEmpty());
            assertTrue(locker.inventory().getStackInSlot(3).is(Items.CARVED_PUMPKIN));
            assertTrue(locker.isWorking());

            IItemHandler pipe = site.items(site.center(), Direction.DOWN);
            assertFalse(pipe.insertItem(1, new ItemStack(Items.IRON_BOOTS), true).isEmpty());
            assertTrue(pipe.insertItem(1, new ItemStack(Items.IRON_LEGGINGS), true).isEmpty());
            assertFalse(pipe.insertItem(1, new ItemStack(Items.STONE), true).isEmpty());
            assertTrue(pipe.extractItem(0, 1, false).is(Items.IRON_BOOTS));
        });
    }

    @Test
    void aChargingLockerCharges(MinecraftServer server) {
        StorageSite.on(server, site -> {
            LockerBlockEntity.Charging locker = site.place(site.center(), "charging_locker/bronze", LockerBlockEntity.Charging.class);
            BatteryItem battery = GTElectric.batteries().map(item -> item.get())
                    .filter(item -> item.holds(EnergyType.ELECTRICITY) && item.fits(new ItemStack(item), EnergyType.ELECTRICITY, 32)).findFirst().orElseThrow();
            // No armor holds energy yet, so a battery has to do.
            locker.inventory().setStackInSlot(0, new ItemStack(battery));
            locker.inventory().setStackInSlot(1, new ItemStack(battery));
            EnergyReceiver receiver = site.site().level.getCapability(GTCapabilities.ENERGY_RECEIVER, site.center(), Direction.UP);
            assertTrue(receiver.takes(EnergyType.ELECTRICITY));
            assertTrue(receiver.takes(EnergyType.LIGHT));
            assertFalse(locker.isWorking());
            assertEquals(5, receiver.insert(EnergyType.ELECTRICITY, 32, 5, true));
            assertEquals(0, battery.stored(locker.inventory().getStackInSlot(0)));
            assertEquals(5, receiver.insert(EnergyType.ELECTRICITY, 32, 5, false));
            assertEquals(160, battery.stored(locker.inventory().getStackInSlot(0)));
            assertEquals(0, receiver.insert(EnergyType.HEAT, 32, 5, false));
            // A battery limits how much goes in at once.
            for (long i = 0; i < battery.capacity() && receiver.insert(EnergyType.ELECTRICITY, 32, 64, false) > 0; i++) {}
            assertTrue(locker.isWorking());
            assertEquals(0, receiver.insert(EnergyType.ELECTRICITY, 32, 5, false));
        });
    }
}
