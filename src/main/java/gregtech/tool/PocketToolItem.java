package gregtech.tool;

import gregtech.GregTech;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * One of the tools of a pocket multitool, or the closed one. Whoever sneaks and uses it on something gets the next one,
 * which is as worn as this one.
 */
public final class PocketToolItem extends MaterialToolItem {
    private final Supplier<? extends MaterialToolItem> tool;
    private final Supplier<? extends Item> next;

    /**
     * @param tool the ordinary tool that it works like, or null for the closed one
     * @param next what it turns into
     */
    public PocketToolItem(ToolProperties properties, Supplier<? extends MaterialToolItem> tool, Supplier<? extends Item> next) {
        super(properties);
        this.tool = tool;
        this.next = next;
    }

    @Override
    public ToolProperties usedAs() {
        return tool == null ? properties() : tool.get().usedAs();
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack stack, List<ItemStack> drops) {
        return tool == null ? 0 : tool.get().convertDrops(event, stack, drops);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return tool == null ? InteractionResult.PASS : tool.get().interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        return tool != null && tool.get().onLeftClickEntity(stack, player, target);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        InteractionResult result = tool == null ? InteractionResult.PASS : tool.get().onItemUseFirst(stack, context);
        Player player = context.getPlayer();
        if (result != InteractionResult.PASS || context.getLevel().isClientSide || player == null || !player.isShiftKeyDown()
                || !letsSwitch(context.getLevel(), context.getClickedPos())) return result;
        player.setItemInHand(context.getHand(), stack.transmuteCopy(next.get(), stack.getCount()));
        return InteractionResult.SUCCESS;
    }

    /** Sneaking may mean something to the machines of other mods. */
    public static boolean letsSwitch(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) == null
                || BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getNamespace().equals(GregTech.MOD_ID);
    }

    @Override
    protected void appendToolText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendToolText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.gregtech.sneak_to_switch").withStyle(ChatFormatting.GRAY));
    }
}
