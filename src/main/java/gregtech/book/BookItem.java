package gregtech.book;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A book of the original that can hold a text: a manual, a material dictionary, or what a player wrote into a book of
 * Minecraft and then dyed. Without one it is empty, and nobody can write into it.
 */
public final class BookItem extends Item {
    /** Below this key plus {@code .empty} and {@code .author}. */
    public static final String TOOLTIP = "item.gregtech.book.tooltip";

    private final boolean hasTooltip;

    /** @param hasTooltip whether there is a text under its name with {@code .tooltip} added */
    public BookItem(boolean hasTooltip) {
        super(new Properties());
        this.hasTooltip = hasTooltip;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (BookText.coverOf(stack).isEmpty()) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) BookText.read(stack);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        addCover(stack, lines);
    }

    /** As in the original, the author only when there is a title. */
    static void addCover(ItemStack stack, List<Component> lines) {
        BookText.coverOf(stack).ifPresentOrElse(cover -> {
            lines.add(Component.literal(cover.title()).withStyle(ChatFormatting.AQUA));
            if (!cover.author().isEmpty()) lines.add(Component.translatable(TOOLTIP + ".author", cover.author()).withStyle(ChatFormatting.AQUA));
        }, () -> lines.add(Component.translatable(TOOLTIP + ".empty").withStyle(ChatFormatting.AQUA)));
    }
}
