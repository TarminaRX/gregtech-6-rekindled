package gregtech.tooltip;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Adds what the original says about materials to the tooltip of every item made of one. */
@EventBusSubscriber(modid = "gregtech", value = Dist.CLIENT)
public final class MaterialTooltips {
    private MaterialTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        Subjects.of(event.getItemStack()).ifPresent(subject ->
                event.getToolTip().addAll(MaterialTooltip.lines(subject, event.getFlags().isAdvanced())));
    }
}
