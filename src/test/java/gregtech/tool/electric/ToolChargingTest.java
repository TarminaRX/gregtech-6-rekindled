package gregtech.tool.electric;

import gregtech.energy.EnergyType;
import gregtech.machine.electric.BatteryBoxBlockEntity;
import gregtech.machine.electric.ElectricSite;
import gregtech.machine.storage.LockerBlockEntity;
import gregtech.machine.storage.table.CraftingTableBlockEntity;
import gregtech.registry.GTElectricTools;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where electric tools get their power from. */
@ExtendWith(EphemeralTestServerProvider.class)
class ToolChargingTest {
    private static final ElectricToolItem DRILL = GTElectricTools.get("mining_drill_lv");

    private static ItemStack empty() {
        return DRILL.create(ToolMaterials.of("Steel", "Orange"), 64_000, 0);
    }

    @Test
    void batteryBoxesFillThemButGetNothingBack(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BatteryBoxBlockEntity box = site.machine(site.center(), "battery_box/lv", Direction.UP, BatteryBoxBlockEntity.class);
            box.inventory().setStackInSlot(0, empty());
            long given = 0;
            // A box first fills its own store to three quarters.
            for (int i = 0; i < 2000; i++) {
                given += 32 * site.insert(site.center(), Direction.DOWN, EnergyType.ELECTRICITY, 32, 8);
                site.tick(box);
            }
            long stored = DRILL.stored(box.inventory().getStackInSlot(0));
            assertTrue(stored > 0 && stored <= given, stored + " of " + given);
            for (int i = 0; i < 100; i++) site.tick(box);
            assertTrue(DRILL.stored(box.inventory().getStackInSlot(0)) >= stored);
        });
    }

    @Test
    void lockersAndCraftingTablesFillThem(MinecraftServer server) {
        ElectricSite.on(server, site -> {
            BlockPos pos = site.center();
            LockerBlockEntity.Charging locker = site.site().place(pos, "charging_locker/bronze", LockerBlockEntity.Charging.class);
            locker.inventory().setStackInSlot(0, empty());
            assertEquals(5, site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 5));
            assertEquals(160, DRILL.stored(locker.inventory().getStackInSlot(0)));

            site.site().level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            var table = site.site().place(pos, "charging_crafting_table/bronze", CraftingTableBlockEntity.class);
            IItemHandlerModifiable slots = table.inventory();
            for (int slot = 0; slot < slots.getSlots(); slot++) slots.setStackInSlot(slot, empty());
            long used = site.insert(pos, Direction.UP, EnergyType.ELECTRICITY, 32, 3);
            long stored = 0;
            for (int slot = 0; slot < slots.getSlots(); slot++) stored += DRILL.stored(slots.getStackInSlot(slot));
            assertEquals(3, used);
            assertEquals(96, stored);
        });
    }

    /** Shapeless recipes count items and do not ask any further. */
    @Test
    void emptyToolsDoNotCountAsIngredients(MinecraftServer server) {
        StackedContents contents = new StackedContents();
        contents.accountStack(empty());
        assertTrue(contents.contents.isEmpty());
        contents.accountStack(DRILL.create(ToolMaterials.of("Steel", "Orange"), 64_000, 1));
        assertEquals(1, contents.contents.size());
    }
}
