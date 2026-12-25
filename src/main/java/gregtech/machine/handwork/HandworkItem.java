package gregtech.machine.handwork;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A block for work by hand in the inventory, which explains how to use it. */
public final class HandworkItem extends BlockItem {
    public HandworkItem(HandworkBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.addAll(((HandworkBlock) getBlock()).description());
    }
}
