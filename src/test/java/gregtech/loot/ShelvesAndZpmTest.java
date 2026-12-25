package gregtech.loot;

import gregtech.machine.electric.BatteryBlockEntity;
import gregtech.machine.electric.PowerCellBlock;
import gregtech.machine.storage.DungeonLoot;
import gregtech.machine.storage.StorageSite;
import gregtech.registry.GTPowerItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class ShelvesAndZpmTest {
    @Test
    void aSideOfAShelfGetsBooksOrPlainOnes(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            double filled = 0;
            for (int shelf = 0; shelf < 500; shelf++) {
                Map<Integer, ItemStack> side = DungeonLoot.shelfSide(level, site.center(), DungeonLoot.byOldName().get("strongholdLibrary").table(),
                        stack -> stack.is(Items.ENCHANTED_BOOK));
                assertTrue(side.keySet().stream().allMatch(slot -> slot >= 0 && slot < 14));
                assertTrue(side.values().stream().allMatch(stack -> stack.getCount() == 1 && (stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK))));
                filled += side.size();
            }
            // 14 tries at 14 slots leave about a third of them empty.
            assertEquals(14 * (1 - Math.pow(13 / 14.0, 14)), filled / 500, 0.3);
        });
    }

    @Test
    void zpmsOfDungeonsAreFullOrEmpty(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ServerLevel level = site.site().level;
            ZpmSource.place(level, site.center(), true);
            assertEquals(GTPowerItems.zpm().capacity(), ((BatteryBlockEntity) level.getBlockEntity(site.center())).stored());
            assertEquals(15, level.getBlockState(site.center()).getValue(PowerCellBlock.CHARGE));
            ZpmSource.place(level, site.center().above(), false);
            assertEquals(0, ((BatteryBlockEntity) level.getBlockEntity(site.center().above())).stored());
        });
    }
}
