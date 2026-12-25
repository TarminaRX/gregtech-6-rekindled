package gregtech.drink;

import gregtech.fluid.FluidContainers;
import gregtech.food.Eating;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** A glass bottle with something in it, which can be drunk if the original lets players do that. */
public class BottleItem extends Item {
    /** Twice as fast as anything else that can be drunk. */
    private static final int SHORTEST = 16;
    private final boolean isDrinkable;
    private final boolean hasTooltip;

    /** @param hasTooltip whether it has a line of its own, under its name with {@code .tooltip} added */
    public BottleItem(int stackSize, boolean isDrinkable, boolean hasTooltip) {
        super(new Properties().stacksTo(stackSize).craftRemainder(Items.GLASS_BOTTLE));
        this.isDrinkable = isDrinkable;
        this.hasTooltip = hasTooltip;
    }

    private Optional<Drink> drink(ItemStack stack) {
        return isDrinkable ? Drinks.of(FluidContainers.contentsOf(stack).getFluid()) : Optional.empty();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return drink(stack).filter(drink -> Drinking.wants(player, drink)).isPresent()
                ? ItemUtils.startUsingInstantly(level, player, hand) : InteractionResultHolder.pass(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return drink(stack).map(drink -> drink.ticks(SHORTEST)).orElse(0);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return drink(stack).map(Drink::animation).orElse(UseAnim.NONE);
    }

    /** The bottle comes back, but not in creative mode, where nothing is used up. */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Optional<Drink> drink = drink(stack);
        if (drink.isEmpty()) return stack;
        ItemStack rest = stack;
        if (!entity.hasInfiniteMaterials()) {
            stack.shrink(1);
            ItemStack empty = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) rest = empty;
            else if (entity instanceof ServerPlayer player && !player.getInventory().add(empty)) player.drop(empty, false);
        }
        if (entity instanceof ServerPlayer player) Eating.swallow(player, drink.get().stat());
        return rest;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (hasTooltip) lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        drink(stack).ifPresent(drink -> drink.describe(lines));
    }
}
