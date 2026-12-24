package gregtech.machine.tank;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A tap or funnel in the inventory. */
public final class FittingItem extends BlockItem {
    private final FittingBlock block;

    public FittingItem(FittingBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(BarrelItem.line("click", ChatFormatting.GOLD));
        lines.add(BarrelItem.line("liquid_proof", ChatFormatting.GOLD));
        if (block.isAcidProof()) lines.add(BarrelItem.line("acid_proof", ChatFormatting.GOLD));
        lines.add(BarrelItem.line("wrench", ChatFormatting.DARK_GRAY));
    }
}
