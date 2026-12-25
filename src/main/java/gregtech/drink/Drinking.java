package gregtech.drink;

import gregtech.food.Eating;
import gregtech.registry.GTDataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.Optional;

/** Drinking out of containers that hold any amount of a fluid, in the hand or in the world. */
public final class Drinking {
    /** One gulp out of a jug takes as long as an apple. */
    private static final int SHORTEST = 32;

    private Drinking() {}

    /** Somebody who is not hungry leaves most drinks alone, except in creative mode. */
    public static boolean wants(Player player, Drink drink) {
        return player.canEat(drink.stat().isAlwaysEdible());
    }

    /** What somebody could drink out of an item, which must not be one of several. */
    private static Optional<Drink> drinkIn(ItemStack stack) {
        return stack.getCount() == 1 ? Drinks.gulpOf(fluidIn(stack)) : Optional.empty();
    }

    private static FluidStack fluidIn(ItemStack stack) {
        return stack.getOrDefault(GTDataComponents.STORED_FLUID, SimpleFluidContent.EMPTY).copy();
    }

    /** For {@code Item.use}. */
    public static InteractionResultHolder<ItemStack> start(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return drinkIn(stack).filter(drink -> wants(player, drink)).isPresent()
                ? ItemUtils.startUsingInstantly(level, player, hand) : InteractionResultHolder.pass(stack);
    }

    /** For {@code Item.getUseDuration}. */
    public static int ticks(ItemStack stack) {
        return drinkIn(stack).map(drink -> drink.ticks(SHORTEST)).orElse(0);
    }

    /** For {@code Item.getUseAnimation}. */
    public static UseAnim animation(ItemStack stack) {
        return drinkIn(stack).map(Drink::animation).orElse(UseAnim.NONE);
    }

    /** For {@code Item.finishUsingItem}. As in the original, a gulp is gone in creative mode as well. */
    public static ItemStack finish(ItemStack stack, LivingEntity entity) {
        drinkIn(stack).ifPresent(drink -> {
            FluidStack fluid = fluidIn(stack);
            fluid.shrink(Drink.AMOUNT);
            if (fluid.isEmpty()) stack.remove(GTDataComponents.STORED_FLUID);
            else stack.set(GTDataComponents.STORED_FLUID, SimpleFluidContent.copyOf(fluid));
            if (entity instanceof ServerPlayer player) Eating.swallow(player, drink.stat());
        });
        return stack;
    }

    /**
     * Drinks from something that stands in the world.
     *
     * @return whether anybody did, in which case one gulp has to be taken away
     */
    public static boolean fromBlock(ServerPlayer player, FluidStack fluid) {
        Optional<Drink> found = Drinks.gulpOf(fluid).filter(drink -> wants(player, drink));
        found.ifPresent(drink -> {
            player.level().playSound(null, player.blockPosition(), drink.stat().isDrink() ? SoundEvents.GENERIC_DRINK : SoundEvents.GENERIC_EAT,
                    SoundSource.PLAYERS, 1, 1);
            Eating.swallow(player, drink.stat());
        });
        return found.isPresent();
    }
}
