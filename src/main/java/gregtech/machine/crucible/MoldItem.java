package gregtech.machine.crucible;

import gregtech.machine.melting.MoldShapes;
import gregtech.material.MaterialUnits;
import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/** A mold in the inventory. It keeps the shape that was carved into it. */
public final class MoldItem extends BlockItem {
    private final MoldBlock block;

    public MoldItem(MoldBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    public static int shapeOf(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.MOLD_SHAPE, MoldShapes.UNCARVED);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int shape = shapeOf(stack);
        lines.add(MoldShapes.formOf(shape)
                .map(form -> CrucibleItem.line("mold", ChatFormatting.AQUA, form.displayName(), String.format(
                        Locale.ROOT, "%.3f", (double) MoldShapes.amountFor(shape) / MaterialUnits.UNIT)))
                .orElseGet(() -> CrucibleItem.line("mold_uncarved", ChatFormatting.AQUA)));
        lines.add(CrucibleItem.line("click", ChatFormatting.GOLD));
        if (block.isAcidProof()) lines.add(CrucibleItem.line("acid_proof", ChatFormatting.GOLD));
        lines.add(CrucibleItem.line("melts_down", ChatFormatting.DARK_RED,
                block.maximumTemperature()));
        lines.add(CrucibleItem.line("contact", ChatFormatting.DARK_RED));
        lines.add(CrucibleItem.line("monkey_wrench", ChatFormatting.DARK_GRAY));
        lines.add(CrucibleItem.line("soft_hammer", ChatFormatting.DARK_GRAY));
    }
}
