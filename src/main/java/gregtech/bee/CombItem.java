package gregtech.bee;

import gregtech.food.Eating;
import gregtech.food.FoodStat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** A comb. Some of them taste sweet. */
public final class CombItem extends Item {
    private static final int EATING_TIME = 32;
    private static final float BODY_TEMPERATURE = 273 + 37;
    private static final FoodStat SNACK = new FoodStat(1, 0.1F, 20, BODY_TEMPERATURE, new FoodStat.Doses(0, 0, 0, 20, 0, 0), List.of(),
            false, false, false, false, false, false, 0);

    private final Comb comb;

    public CombItem(Comb comb) {
        super(new Properties());
        this.comb = comb;
    }

    public Comb comb() {
        return comb;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return comb.isEdible() ? UseAnim.EAT : UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return comb.isEdible() ? EATING_TIME : 0;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!comb.isEdible()) return InteractionResultHolder.pass(stack);
        if (!player.canEat(SNACK.isAlwaysEdible())) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!comb.isEdible()) return stack;
        if (user instanceof ServerPlayer player) {
            Eating.swallow(player, SNACK);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }
        stack.consume(1, user);
        return stack;
    }
}
