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

/** Tells how many neutrons are in a reactor. It never wears. */
public final class GeigerCounterItem extends Item {
    /** Not made of a material. This only tells blocks which tool it is. */
    public static final ToolProperties TOOL = ToolProperties.inOnePiece(0, "geiger_counter").drawnWith();

    public GeigerCounterItem() {
        super(new Properties());
    }

    /** Goes before the block's own reaction, which would use up the click. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack counter, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || context.getPlayer() == null
                || !(level.getBlockState(context.getClickedPos()).getBlock() instanceof ToolTarget block)) return InteractionResult.PASS;
        return block.useTool(TOOL, context) > 0 ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
