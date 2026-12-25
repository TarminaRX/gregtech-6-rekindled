package gregtech.food;

import gregtech.TestLevels;
import gregtech.TestPlayers;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.MaterialCatalog;
import gregtech.registry.GTFood;
import gregtech.registry.GTWoods;
import gregtech.registry.MaterialItemLookup;
import gregtech.registry.OldItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What other parts of the mod know about food. */
@ExtendWith(EphemeralTestServerProvider.class)
class FoodElsewhereTest {
    @Test
    void nutsFromTreesAreFood(MinecraftServer server) {
        server.executeBlocking(() -> {
            ServerPlayer player = TestPlayers.holding(TestLevels.overworld(server), GTWoods.HAZELNUT.toStack());
            player.getFoodData().setFoodLevel(2);
            ItemStack nut = player.getMainHandItem();
            assertEquals(16, nut.getUseDuration(player));
            nut.finishUsingItem(player.level(), player);
            assertEquals(16, player.getData(GTFood.BODY).fat());
            assertEquals(4, player.getFoodData().getFoodLevel());
            assertTrue(nut.isEmpty());
        });
    }

    @Test
    void barsAreIngots() {
        MaterialCatalog catalog = MaterialCatalog.get();
        assertEquals(GTFood.food(32_101).get(), MaterialItemLookup.find(catalog.form("ingot"), catalog.material("Tofu")).orElseThrow());
        assertEquals("Butter", MaterialItemLookup.contentOf(GTFood.food(32_117).toStack()).orElseThrow().material().name());
    }

    @Test
    void ribsAreMeatAndBone() {
        assertEquals(2, ItemContents.of(GTFood.food(1200).toStack()).orElseThrow().size());
    }

    @Test
    void cookedSalmonIsNotCod() {
        assertEquals(Set.of(Items.COOKED_COD), OldItems.find("minecraft:cooked_fished", 0));
        assertEquals(Set.of(Items.COOKED_SALMON), OldItems.find("minecraft:cooked_fished", 1));
    }
}
