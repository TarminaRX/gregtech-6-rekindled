package gregtech.item;

import gregtech.book.BookText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Something printed. The tooltip says what is on it. */
public final class PaperItem extends Item {
    /** Under this key plus {@code .empty}, {@code .author} and {@code .block}. */
    public static final String TOOLTIP = "item.gregtech.paper.tooltip";

    private final boolean hasTooltip;

    /** @param hasTooltip whether there is a text under its name with {@code .tooltip} added */
    public PaperItem(boolean hasTooltip) {
        super(new Properties());
        this.hasTooltip = hasTooltip;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        else addBook(stack, lines);
        UsbData.of(stack, UsbData.CANVAS).flatMap(CanvasPicture::read).ifPresent(state ->
                lines.add(Component.translatable(TOOLTIP + ".block", state.getBlock().getName()).withStyle(ChatFormatting.AQUA)));
    }

    /** Printed pages are the only ones without a text of their own. They hold a book of a player or of the original. */
    private static void addBook(ItemStack stack, List<Component> lines) {
        BookText.coverOf(stack).ifPresentOrElse(cover -> {
            lines.add(Component.literal(cover.title()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable(TOOLTIP + ".author", cover.author()).withStyle(ChatFormatting.AQUA));
        }, () -> lines.add(Component.translatable(TOOLTIP + ".empty").withStyle(ChatFormatting.AQUA)));
    }
}
