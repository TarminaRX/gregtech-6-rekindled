package gregtech.machine.crucible;

import gregtech.material.MaterialCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A basin in the inventory. */
public final class BasinItem extends BlockItem {
    private final BasinBlock block;

    public BasinItem(BasinBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(CrucibleItem.line("basin", ChatFormatting.AQUA, MaterialCatalog.get().form(BasinBlock.CASTING).displayName()));
        lines.add(CrucibleItem.line("click", ChatFormatting.GOLD));
        if (block.isAcidProof()) lines.add(CrucibleItem.line("acid_proof", ChatFormatting.GOLD));
        lines.add(CrucibleItem.line("melts_down", ChatFormatting.DARK_RED, block.maximumTemperature()));
        lines.add(CrucibleItem.line("contact", ChatFormatting.DARK_RED));
    }
}
