package gregtech.tooltip;

import gregtech.item.FluidDisplayItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Adds what the original says about materials to the tooltip of every item made of one, and what fluid displays do in creative mode. */
@EventBusSubscriber(modid = "gregtech", value = Dist.CLIENT)
public final class MaterialTooltips {
    private MaterialTooltips() {}

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        Subjects.of(event.getItemStack()).ifPresent(subject ->
                event.getToolTip().addAll(MaterialTooltip.lines(subject, event.getFlags().isAdvanced())));
        if (event.getItemStack().getItem() instanceof FluidDisplayItem && event.getEntity() != null && event.getEntity().hasInfiniteMaterials()) {
            event.getToolTip().add(Component.translatableWithFallback("tooltip.gregtech.fluid.creative_fill", "Rightclick Blocks to fill their Tanks with this Fluid!")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}
