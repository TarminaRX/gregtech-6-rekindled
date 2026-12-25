package gregtech.food;

import gregtech.GregTech;
import gregtech.registry.GTFood;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Feeding animals by hand, as far as tags cannot say it. Cats, dogs and pigs find their food by tags, and grass is
 * no business of this class.
 *
 * <p>This happens before the animal itself reacts, or a horse would let one ride.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class AnimalFeeding {
    private static final int CHOCOLATE = 32_109;
    private static final int CURE_ALL = 31_999;

    private static final int POISON_TICKS = 120;
    private static final int AVERAGE_CURE_TICKS = 500;
    private static final int SHORTEST_CURE_TICKS = 500;

    private AnimalFeeding() {}

    @SubscribeEvent
    static void onClick(PlayerInteractEvent.EntityInteract event) {
        InteractionResult result = feed(event.getEntity(), event.getHand(), event.getTarget());
        if (result == InteractionResult.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    static InteractionResult feed(Player player, InteractionHand hand, Entity target) {
        ItemStack stack = player.getItemInHand(hand);
        boolean isUsed = stack.is(GTFood.food(CHOCOLATE)) && poison(target) || stack.is(GTFood.food(CURE_ALL)) && cure(player, target);
        if (!isUsed) return InteractionResult.PASS;
        stack.consume(1, player);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** No pet and no farm animal can stand chocolate. */
    private static boolean poison(Entity target) {
        if (!(target instanceof Animal animal)) return false;
        if (animal.level().isClientSide) return true;
        animal.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS));
        if (animal instanceof AbstractHorse) playEating(animal);
        return true;
    }

    /** Needs no weakness first, unlike a golden apple. */
    private static boolean cure(Player player, Entity target) {
        if (!(target instanceof ZombieVillager villager) || villager.isConverting()) return false;
        if (!(player instanceof ServerPlayer)) return true;
        // Nothing but loading can start this from outside.
        CompoundTag data = villager.saveWithoutId(new CompoundTag());
        data.putInt("ConversionTime", villager.getRandom().nextInt(2 * AVERAGE_CURE_TICKS) + SHORTEST_CURE_TICKS);
        data.putIntArray("ConversionPlayer", UUIDUtil.uuidToIntArray(player.getUUID()));
        villager.load(data);
        return true;
    }

    private static void playEating(Animal animal) {
        Level level = animal.level();
        level.playSound(null, animal, SoundEvents.HORSE_EAT, animal.getSoundSource(), 1, 1 + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F);
    }
}
