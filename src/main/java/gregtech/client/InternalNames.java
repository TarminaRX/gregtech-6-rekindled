package gregtech.client;

import gregtech.GregTech;
import gregtech.config.GTConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** The client setting InternalNames: a line under the name of every item with what it is registered as. */
@EventBusSubscriber(modid = GregTech.MOD_ID, value = Dist.CLIENT)
public final class InternalNames {
    private InternalNames() {}

    @SubscribeEvent
    static void tooltip(ItemTooltipEvent event) {
        if (!GTConfig.Client.INTERNAL_NAMES.get() || event.getToolTip().isEmpty()) return;
        event.getToolTip().add(1, Component.literal(BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).toString())
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
