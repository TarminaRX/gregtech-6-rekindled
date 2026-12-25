package gregtech.machine.storage.shelf;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A bookshelf or bottle crate in the inventory. */
public final class OpenShelfItem extends BlockItem {
    public OpenShelfItem(OpenShelfBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(line("click", ChatFormatting.GOLD));
        if (getBlock() instanceof BookshelfBlock) {
            lines.add(line("pincers", ChatFormatting.DARK_GRAY));
            lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        }
        lines.add(line("wrench", ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.mass_storage." + key).withStyle(color);
    }
}
