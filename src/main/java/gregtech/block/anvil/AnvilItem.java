package gregtech.block.anvil;

import gregtech.registry.GTDataComponents;
import gregtech.tool.Hammerable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** An anvil in the inventory. It remembers how worn it is. */
public final class AnvilItem extends BlockItem {
    private static final int STACK_SIZE = 16;

    public AnvilItem(AnvilBlock block) {
        super(block, new Properties()
                .stacksTo(STACK_SIZE)
                .component(GTDataComponents.ANVIL_DURABILITY, block.type().durability()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        long durability = stack.getOrDefault(GTDataComponents.ANVIL_DURABILITY, 0L);
        String hits = String.format("%,d", Math.ceilDiv(durability, Hammerable.NORMAL_EFFORT));
        lines.add(Component.translatable("tooltip.gregtech.anvil.durability", hits).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.anvil.usage").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.gregtech.anvil.click").withStyle(ChatFormatting.GOLD));
    }
}
