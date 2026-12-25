package gregtech.food;

import gregtech.GregTech;
import gregtech.config.GTConfig;
import gregtech.registry.GTFood;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * What too much of something does to players. The first quarter of 100 does nothing, and everything above is worse. From 100 on it
 * is deadly, which the original's settings call NutritionSystem and DeathByOverdosingCertainFoods. Both are on by default.
 */
@EventBusSubscriber(modid = GregTech.MOD_ID)
public final class Overdose {
    static final ResourceKey<DamageType> EXPLODED = damage("exploded");

    private static final int TICKS_BETWEEN_ATTACKS = 50;
    private static final int TICKS_TO_RECOVER = 100;
    private static final int STEP = 25;
    private static final int DEADLY_STAGE = 4;
    private static final float DAMAGE = 2;
    private static final int GOOD_TICKS = 300;
    private static final int BAD_TICKS = 1200;

    /**
     * @param goodEffects start at the first stage
     * @param badEffect   starts later
     * @param firstBad    the stage at which it starts
     */
    private record Habit(ToIntFunction<Body> level, List<Holder<MobEffect>> goodEffects, Holder<MobEffect> badEffect, int firstBad, ResourceKey<DamageType> death) {}

    private static final List<Habit> HABITS = List.of(
            new Habit(Body::alcohol, List.of(MobEffects.DAMAGE_BOOST), MobEffects.CONFUSION, 2, damage("alcohol")),
            new Habit(Body::caffeine, List.of(MobEffects.DIG_SPEED), MobEffects.WEAKNESS, 2, damage("caffeine")),
            new Habit(Body::fat, List.of(MobEffects.DAMAGE_RESISTANCE), MobEffects.MOVEMENT_SLOWDOWN, 2, damage("fat")),
            new Habit(Body::sugar, List.of(MobEffects.MOVEMENT_SPEED, MobEffects.JUMP), MobEffects.DIG_SLOWDOWN, 2, damage("sugar")),
            new Habit(Body::dehydration, List.of(), MobEffects.HUNGER, 1, damage("dehydration")));

    private Overdose() {}

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !player.isAlive()) return;
        long time = player.level().getGameTime();
        if (time % TICKS_BETWEEN_ATTACKS != 0) return;
        attack(player);
        if (time % TICKS_TO_RECOVER == 0) recover(player);
    }

    static void attack(Player player) {
        Body body = player.getData(GTFood.BODY);
        for (Habit habit : HABITS) {
            int stage = Math.min(DEADLY_STAGE, habit.level.applyAsInt(body) / STEP);
            if (stage == 0 || isNutrition(habit) && !GTConfig.Server.NUTRITION_SYSTEM.get()) continue;
            float harm = harm(player.getHealth());
            if (stage == DEADLY_STAGE && harm > 0) player.hurt(player.damageSources().source(habit.death), harm);
            if (stage >= habit.firstBad) player.addEffect(new MobEffectInstance(habit.badEffect, BAD_TICKS, stage - habit.firstBad));
            for (Holder<MobEffect> effect : habit.goodEffects) player.addEffect(new MobEffectInstance(effect, GOOD_TICKS, stage - 1));
        }
    }

    /** Without the setting DeathByOverdosingCertainFoods it hurts less, and only as long as that leaves a heart. */
    static float harm(float health) {
        if (GTConfig.Server.FOOD_OVERDOSE_DEATH.get()) return DAMAGE;
        return health >= 2 ? 1 : 0;
    }

    /** Fat and sugar, which the setting NutritionSystem turns off. */
    private static boolean isNutrition(Habit habit) {
        return habit == HABITS.get(2) || habit == HABITS.get(3);
    }

    static void recover(Player player) {
        Body body = player.getData(GTFood.BODY);
        if (!body.equals(Body.CLEAN)) player.setData(GTFood.BODY, body.recovered());
    }

    private static ResourceKey<DamageType> damage(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id(name));
    }
}
