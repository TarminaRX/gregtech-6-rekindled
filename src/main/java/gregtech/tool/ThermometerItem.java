package gregtech.tool;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** Tells how hot a block is. It never wears. */
public final class ThermometerItem extends Item {
    public ThermometerItem() {
        super(new Properties());
    }

    /** Goes before the block's own reaction, so that measuring a crucible does not take something out of it. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack thermometer, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || context.getPlayer() == null
                || !(level.getBlockState(context.getClickedPos()).getBlock() instanceof ToolTarget block)) {
            return InteractionResult.PASS;
        }
        return block.useTool(ToolTypes.THERMOMETER, context) > 0 ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
