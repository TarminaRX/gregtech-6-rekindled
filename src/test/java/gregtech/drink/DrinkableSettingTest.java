package gregtech.drink;

import gregtech.config.GTConfig;
import gregtech.config.Setting;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** drinks_always_drinkable: on, every drink needs no thirst. */
@ExtendWith(EphemeralTestServerProvider.class)
class DrinkableSettingTest {
    @Test
    void everyDrinkCanBeAlwaysDrinkable(MinecraftServer server) {
        assertTrue(Drinks.all().stream().anyMatch(drink -> !drink.stat().isAlwaysEdible()));
        assertFalse(Drinks.isAlwaysEdible(false));
        try (Setting.Restore on = GTConfig.Startup.DRINKS_ALWAYS_DRINKABLE.set(true)) {
            assertTrue(Drinks.isAlwaysEdible(false));
        }
    }
}
