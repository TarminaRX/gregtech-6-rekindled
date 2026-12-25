package gregtech.food.sandwich;

import gregtech.food.Eating;
import gregtech.food.FoodStats;
import gregtech.food.FoodTooltips;
import gregtech.registry.GTFood;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** A sandwich to eat, or to put down while sneaking. */
public final class SandwichItem extends BlockItem {
    /** However much there is on it. */
    private static final int TICKS_TO_EAT = 32;

    public SandwichItem(SandwichBlock block) {
        super(block, new Properties().stacksTo(Sandwich.MOST));
    }

    public static Sandwich contentsOf(ItemStack stack) {
        Sandwich sandwich = stack.get(GTFood.SANDWICH);
        return sandwich == null ? Sandwich.ordinary() : sandwich;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Player player = context.getPlayer();
        return player == null || player.isSecondaryUseActive() ? super.place(context) : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.canEat(false)) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity eater) {
        return TICKS_TO_EAT;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        if (eater instanceof ServerPlayer player) {
            Sandwich sandwich = contentsOf(stack);
            Eating.swallowAll(player, sandwich.hunger(), sandwich.saturation(),
                    sandwich.ingredients().stream().flatMap(ingredient -> FoodStats.of(ingredient).stream()).toList());
        }
        stack.consume(1, eater);
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Sandwich sandwich = contentsOf(stack);
        FoodTooltips.add(sandwich.hunger(), sandwich.saturation(), lines);
        sandwich.ingredients().reversed().forEach(ingredient -> lines.add(ingredient.getHoverName().copy().withStyle(ChatFormatting.GRAY)));
    }
}
