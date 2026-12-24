package gregtech.machine.crucible;

import gregtech.machine.melting.CrucibleProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A crucible in the inventory, with what one should know before heating it. */
public final class CrucibleItem extends BlockItem {
    private final CrucibleBlock block;

    public CrucibleItem(CrucibleBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        CrucibleProcess process = new CrucibleProcess(block.material(), block.isAcidProof());
        lines.add(line("heat", ChatFormatting.AQUA));
        lines.add(line("thermal_mass", ChatFormatting.YELLOW, process.ownWeight()));
        lines.add(line("melts_down", ChatFormatting.DARK_RED, process.maximumTemperature()));
        lines.add(line("air", ChatFormatting.WHITE));
        if (block.isAcidProof()) lines.add(line("acid_proof", ChatFormatting.GOLD));
        lines.add(line("fire", ChatFormatting.DARK_RED));
        lines.add(line("contact", ChatFormatting.DARK_RED));
        lines.add(line("thermometer", ChatFormatting.DARK_GRAY));
        lines.add(line("shovel", ChatFormatting.DARK_GRAY));
    }

    static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.crucible." + key, values).withStyle(color);
    }
}
