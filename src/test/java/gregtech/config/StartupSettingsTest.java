package gregtech.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The recipes that settings take away, through the condition in their files. */
@ExtendWith(EphemeralTestServerProvider.class)
class StartupSettingsTest {
    @Test
    void theDefaultsKeepVanillaTablesAndChestsButNotCharcoal(MinecraftServer server) {
        var recipes = server.getRecipeManager();
        assertTrue(recipes.byKey(ResourceLocation.withDefaultNamespace("enchanting_table")).isPresent());
        assertTrue(recipes.byKey(ResourceLocation.withDefaultNamespace("ender_chest")).isPresent());
        assertTrue(recipes.byKey(ResourceLocation.withDefaultNamespace("torch")).isPresent());
        assertFalse(recipes.byKey(ResourceLocation.withDefaultNamespace("charcoal")).isPresent());
    }

    @Test
    void theConditionFollowsTheSettings(MinecraftServer server) {
        ICondition.IContext context = ICondition.IContext.EMPTY;
        for (Setting<Boolean> setting : List.of(GTConfig.Startup.NO_ENCHANTING_TABLE, GTConfig.Startup.NO_ENDER_CHEST,
                GTConfig.Startup.NO_TORCHES_FROM_COAL, GTConfig.Startup.NO_CHARCOAL_FROM_LOGS)) {
            SettingCondition present = new SettingCondition(setting.name(), false);
            boolean before = present.test(context);
            try (Setting.Restore changed = setting.set(!setting.defaultValue())) {
                assertTrue(before != present.test(context), setting.name());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new SettingCondition("general.Nonsense", true).test(context));
    }
}
