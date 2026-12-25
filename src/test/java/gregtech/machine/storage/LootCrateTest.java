package gregtech.machine.storage;

import gregtech.registry.GTStorageBlocks;
import gregtech.registry.GTStorage;
import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(EphemeralTestServerProvider.class)
class LootCrateTest {
    @Test
    void aCrowbarOpensIt(MinecraftServer server) {
        StorageSite.on(server, site -> {
            for (int round = 0; round < 20; round++) {
                site.site().level.setBlockAndUpdate(site.center(), GTStorage.LOOT_CRATE.get().defaultBlockState());
                ServerPlayer player = site.player(StorageSite.tool(GTTools.CROWBAR.get()));
                List<ItemEntity> dropped = site.site().itemsDroppedBy(() -> site.click(player, Direction.UP));
                assertTrue(site.site().level.getBlockState(site.center()).isAir());
                assertEquals(2, dropped.size());
                assertFalse(dropped.getFirst().getItem().isEmpty());
                assertTrue(dropped.getLast().getItem().is(GTStorageBlocks.EMPTY_CRATE.asItem()));
                assertTrue(ToolWear.current(player.getMainHandItem()) > 0);
            }
        });
    }

    @Test
    void otherToolsLeaveItClosed(MinecraftServer server) {
        StorageSite.on(server, site -> {
            site.site().level.setBlockAndUpdate(site.center(), GTStorage.LOOT_CRATE.get().defaultBlockState());
            site.click(site.player(StorageSite.tool(GTTools.WRENCH.get())), Direction.UP);
            assertFalse(site.site().level.getBlockState(site.center()).isAir());
        });
    }
}
