package gregtech.food;

import gregtech.TestPlayers;
import gregtech.config.GTConfig.Server;
import gregtech.config.Setting;
import gregtech.machine.TestSite;
import gregtech.registry.GTFood;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** NutritionSystem and DeathByOverdosingCertainFoods with the value that turns them off. */
@ExtendWith(EphemeralTestServerProvider.class)
class OverdoseSettingsTest {
    @Test
    void fatOnlyHarmsWithTheNutritionSystem(MinecraftServer server) {
        TestSite.on(server, site -> {
            ServerPlayer player = player(site, new Body(0, 0, 0, 0, 100));
            try (Setting.Restore off = Server.NUTRITION_SYSTEM.set(false)) {
                Overdose.attack(player);
            }
            assertFalse(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
            Overdose.attack(player);
            assertTrue(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
        });
    }

    @Test
    void withoutDeathAnOverdoseLeavesAHeart(MinecraftServer server) {
        assertEquals(2, Overdose.harm(1));
        try (Setting.Restore off = Server.FOOD_OVERDOSE_DEATH.set(false)) {
            assertEquals(1, Overdose.harm(20));
            assertEquals(0, Overdose.harm(1.5F));
        }
    }

    private static ServerPlayer player(TestSite site, Body body) {
        ServerPlayer player = TestPlayers.holding(site.level, ItemStack.EMPTY);
        player.setGameMode(GameType.SURVIVAL);
        player.setData(GTFood.BODY, body);
        return player;
    }
}
