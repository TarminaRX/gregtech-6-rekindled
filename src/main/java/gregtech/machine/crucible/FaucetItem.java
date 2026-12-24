package gregtech.machine.crucible;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A faucet in the inventory. */
public final class FaucetItem extends BlockItem {
    private final FaucetBlock block;

    public FaucetItem(FaucetBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(CrucibleItem.line("click_anywhere", ChatFormatting.GOLD));
        if (block.isAcidProof()) lines.add(CrucibleItem.line("acid_proof", ChatFormatting.GOLD));
        lines.add(CrucibleItem.line("melts_down", ChatFormatting.DARK_RED, block.maximumTemperature()));
        lines.add(CrucibleItem.line("monkey_wrench", ChatFormatting.DARK_GRAY));
    }
}
