package gregtech.block.plant;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.function.Predicate;

/** Grass and grain are food for cows, sheep and horses. An event, because a horse would throw the rider off before it looks at the item. */
public final class GrassFeeding {
    private static final int SECONDS_OF_GROWTH = 30;
    private static final int TEMPER = 2;

    private GrassFeeding() {}

    /** @param isFood which items to handle */
    public static void feed(PlayerInteractEvent.EntityInteract event, Predicate<ItemStack> isFood) {
        ItemStack food = event.getItemStack();
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !isFood.test(food) || !eat(event.getTarget(), player)) return;
        if (!event.getLevel().isClientSide) food.consume(1, player);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    private static boolean eat(Entity entity, Player player) {
        if (!entity.isAlive()) return false;
        if (entity instanceof AbstractHorse horse) return eat(horse);
        if (!(entity instanceof Cow) && !(entity instanceof Sheep)) return false;
        Animal animal = (Animal) entity;
        if (animal.getAge() != 0 || animal.isInLove()) return false;
        if (!animal.level().isClientSide) animal.setInLove(player);
        return true;
    }

    private static boolean eat(AbstractHorse horse) {
        boolean isHurt = horse.getHealth() < horse.getMaxHealth();
        if (!isHurt && !horse.isBaby() && horse.isTamed()) return false;
        Level level = horse.level();
        if (level.isClientSide) return true;
        if (isHurt) horse.heal(1);
        if (horse.isBaby()) horse.ageUp(SECONDS_OF_GROWTH);
        horse.modifyTemper(TEMPER);
        level.playSound(null, horse, SoundEvents.HORSE_EAT, SoundSource.NEUTRAL, 1, 1 + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F);
        return true;
    }
}
