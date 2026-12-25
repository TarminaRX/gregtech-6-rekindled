package gregtech.block.plant;

import gregtech.registry.GTBushes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Tells what grows on a bush. */
public final class BerryBushItem extends BlockItem {
    public BerryBushItem(Block block) {
        super(block, new Item.Properties());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        Item berry = stack.get(GTBushes.BERRY);
        lines.add((berry == null ? Component.translatable("tooltip.gregtech.bush.empty") : berry.getDescription().copy()).withStyle(ChatFormatting.AQUA));
    }
}
