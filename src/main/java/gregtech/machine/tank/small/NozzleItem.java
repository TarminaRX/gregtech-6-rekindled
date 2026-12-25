package gregtech.machine.tank.small;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** A nozzle or cap nozzle in the inventory. */
public final class NozzleItem extends BlockItem {
    private final NozzleBlock block;

    public NozzleItem(NozzleBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    /** Nobody is in its way. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(SmallContainerItem.line("click", ChatFormatting.GOLD));
        lines.add(SmallContainerItem.line("gas_proof", ChatFormatting.GOLD));
        if (block.isAcidProof()) lines.add(SmallContainerItem.line("acid_proof", ChatFormatting.GOLD));
        lines.add(SmallContainerItem.line("wrench", ChatFormatting.DARK_GRAY));
    }
}
