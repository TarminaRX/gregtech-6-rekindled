package gregtech.food;

import gregtech.food.FoodStat.Doses;
import gregtech.machine.reactor.Radiation;
import gregtech.registry.GTFood;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.EffectCures;

import java.util.List;

/** Lets players feel what they swallow. */
public final class Eating {
    private static final int PERCENT = 100;
    private static final float EXPLOSION = 4;

    private Eating() {}

    /** Does everything that one portion does to a player. Taking away the item, or the fluid, is up to the caller. */
    public static void swallow(ServerPlayer player, FoodStat food) {
        fill(player, food.hunger(), food.saturation());
        digest(player, food, true);
    }

    /** Eats several things in one go, which together fill the stomach as much as the first two numbers say. */
    public static void swallowAll(ServerPlayer player, int hunger, float saturation, List<FoodStat> parts) {
        fill(player, hunger, saturation);
        for (int i = 0; i < parts.size(); i++) digest(player, parts.get(i), i == 0);
    }

    private static void fill(Player player, int hunger, float saturation) {
        if (hunger * saturation > 0) player.getFoodData().eat(hunger, saturation);
    }

    /** Everything but filling the stomach. */
    private static void digest(ServerPlayer player, FoodStat food, boolean burps) {
        Level level = player.level();
        RandomSource random = player.getRandom();
        if (burps) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5F, random.nextFloat() * 0.1F + 0.9F);
        }
        if (food.extinguishes()) player.clearFire();
        // More than a full breath lasts as long as one stays under water.
        if (food.air() > 0) player.setAirSupply(player.getAirSupply() + food.air());
        if (food.cures()) player.removeEffectsCuredBy(EffectCures.MILK);
        for (FoodStat.Chance chance : food.effects()) {
            if (random.nextInt(PERCENT) < chance.percent()) player.addEffect(new MobEffectInstance(chance.effect(), chance.ticks(), chance.amplifier()));
        }
        if (food.explodes()) {
            level.explode(player, player.getX(), player.getY(), player.getZ(), EXPLOSION, true, Level.ExplosionInteraction.BLOCK);
            player.hurt(level.damageSources().source(Overdose.EXPLODED), Float.MAX_VALUE);
        }
        absorb(player, food.doses());
    }

    /** Lets something build up in the body, or go away. */
    public static void absorb(Player player, Doses doses) {
        Body before = player.getData(GTFood.BODY);
        Body after = before.plus(doses);
        if (!after.equals(before)) player.setData(GTFood.BODY, after);
        Radiation.changeDose(player, doses.radiation());
    }
}
