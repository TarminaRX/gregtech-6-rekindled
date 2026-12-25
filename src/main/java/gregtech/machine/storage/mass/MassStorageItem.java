package gregtech.machine.storage.mass;

import gregtech.registry.GTMassStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A mass storage in the inventory. It only has something in it if it was taped before it was picked up. */
public final class MassStorageItem extends BlockItem {
    private final MassStorageBlock block;

    public MassStorageItem(MassStorageBlock block) {
        super(block, new Properties().stacksTo(block.definition().stackSize()));
        this.block = block;
    }

    public static MassStorageContents contentsOf(ItemStack stack) {
        return stack.getOrDefault(GTMassStorage.CONTENTS, MassStorageContents.EMPTY);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return contentsOf(stack).hasKind() ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        MassStorageContents contents = contentsOf(stack);
        if (contents.hasKind()) {
            lines.add(line("contents", ChatFormatting.YELLOW, contents.kind().getHoverName(),
                    Component.literal(String.format("%,d", contents.amount())).withStyle(ChatFormatting.WHITE)));
        }
        lines.add(line("capacity", ChatFormatting.AQUA, String.format("%,d", block.capacity())));
        lines.add(line("crafting_tables", ChatFormatting.AQUA));
        lines.add(line("pincers", ChatFormatting.DARK_GRAY));
        lines.add(line("cutter", ChatFormatting.DARK_GRAY));
        lines.add(line("screwdriver", ChatFormatting.DARK_GRAY));
        lines.add(line("monkey_wrench", ChatFormatting.DARK_GRAY));
        if (contents.has(MassStorageContents.TAPED)) {
            lines.add(line("untape", ChatFormatting.DARK_GRAY));
        } else {
            lines.add(line("soft_hammer", ChatFormatting.DARK_GRAY));
            lines.add(line("tape", ChatFormatting.DARK_GRAY));
        }
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("wrench", ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.mass_storage." + key, values).withStyle(color);
    }
}
