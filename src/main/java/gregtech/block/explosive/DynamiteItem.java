package gregtech.block.explosive;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Sticks of explosives in the inventory. */
public final class DynamiteItem extends BlockItem {
    private final DynamiteBlock block;

    public DynamiteItem(DynamiteBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("power", ChatFormatting.AQUA, block.power()));
        lines.add(line("range", ChatFormatting.AQUA));
        if (block.fortune() > 0) lines.add(line("fortune", ChatFormatting.LIGHT_PURPLE, block.fortune()));
        lines.add(line("ignite", ChatFormatting.GOLD));
        lines.add(line("explosive", ChatFormatting.RED));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.dynamite." + key, values).withStyle(color);
    }
}
