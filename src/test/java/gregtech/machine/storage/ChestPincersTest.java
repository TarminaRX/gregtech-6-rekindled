package gregtech.machine.storage;

import gregtech.registry.GTTools;
import gregtech.tool.ToolWear;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Pincers take everything out of a chest that fits, as in the original, and wear by the number of items. */
@ExtendWith(EphemeralTestServerProvider.class)
class ChestPincersTest {
    @Test
    void pincersEmptyAChest(MinecraftServer server) {
        StorageSite.on(server, site -> {
            ChestBlockEntity chest = site.place(site.center(), "chest/bronze", ChestBlockEntity.class);
            chest.inventory().setStackInSlot(0, new ItemStack(Items.STONE, 64));
            ServerPlayer player = site.player(StorageSite.tool(GTTools.PINCERS.get()));
            assertEquals(InteractionResult.SUCCESS, site.click(player, site.center(), Direction.UP, StorageSite.MIDDLE));
            assertEquals(64, player.getInventory().countItem(Items.STONE));
            assertFalse(StorageSite.hasMenu(player), "Pincers do not open it");
            // 64 of 10,000 at 100 for a normal use.
            assertEquals(1, ToolWear.current(player.getMainHandItem()));

            assertEquals(InteractionResult.SUCCESS, site.click(player, site.center(), Direction.UP, StorageSite.MIDDLE));
            assertEquals(2, ToolWear.current(player.getMainHandItem()), "Finding nothing costs the least");
        });
    }
}
