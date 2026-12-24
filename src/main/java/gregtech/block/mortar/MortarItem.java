package gregtech.block.mortar;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A mortar in the inventory, which explains how to use it. */
public final class MortarItem extends BlockItem {
    public MortarItem(MortarBlock block) {
        super(block, new Properties().stacksTo(block.type().definition().stackSize()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.gregtech.mortar.recipes").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.mortar.usage").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.mortar.click").withStyle(ChatFormatting.GOLD));
    }
}
