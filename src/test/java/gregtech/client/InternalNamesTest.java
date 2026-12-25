package gregtech.client;

import gregtech.config.GTConfig;
import gregtech.config.Setting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** InternalNames: on, tooltips show what an item is registered as. */
@ExtendWith(EphemeralTestServerProvider.class)
class InternalNamesTest {
    @Test
    void tooltipsCanShowTheRegisteredName(MinecraftServer server) {
        assertEquals(1, tooltip().size());
        try (Setting.Restore on = GTConfig.Client.INTERNAL_NAMES.set(true)) {
            List<Component> lines = tooltip();
            assertEquals("minecraft:flint", lines.get(1).getString());
        }
    }

    private static List<Component> tooltip() {
        List<Component> lines = new ArrayList<>(List.of(Component.literal("Flint")));
        InternalNames.tooltip(new ItemTooltipEvent(new ItemStack(Items.FLINT), null, lines, TooltipFlag.NORMAL, Item.TooltipContext.EMPTY));
        return lines;
    }
}
