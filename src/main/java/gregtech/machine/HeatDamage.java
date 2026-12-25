package gregtech.machine;

import gregtech.GregTech;
import gregtech.suit.Protection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Burns from touching something hot. Unlike fire, this does not set anyone alight. */
public final class HeatDamage {
    private static final ResourceKey<DamageType> HEAT = damageType("heat");
    private static final ResourceKey<DamageType> FROST = damageType("frost");
    /** Everything between these temperatures, in Kelvin, is harmless. */
    private static final long HOT = 320;
    private static final long COLD = 260;

    private HeatDamage() {}

    /** @return whether it can hurt this at all */
    public static boolean apply(Entity entity, float damage) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) return false;
        if (living.getType() == EntityType.BLAZE || living.hasEffect(MobEffects.FIRE_RESISTANCE) || Protection.HEAT.covers(living)) return false;
        living.hurt(living.damageSources().source(HEAT), damage);
        return true;
    }

    /**
     * Burns or freezes, depending on the temperature.
     *
     * @param temperature in Kelvin
     * @param limit       the most damage it can do
     * @return whether it did anything
     */
    public static boolean touch(Entity entity, long temperature, float limit) {
        return touch(entity, temperature, 1, limit);
    }

    /** @param factor how much worse it is than a mere touch */
    public static boolean touch(Entity entity, long temperature, float factor, float limit) {
        if (temperature > HOT) return apply(entity, Math.clamp(factor * burn(temperature), 1, limit));
        if (temperature >= COLD || !(entity instanceof LivingEntity living) || !living.isAlive() || Protection.FROST.covers(living)) return false;
        living.hurt(living.damageSources().source(FROST), Math.clamp(factor * (270 - temperature) / 25F, 1, limit));
        return true;
    }

    /** What a splash or a cloud of something hot does. */
    public static float burn(long temperature) {
        return (temperature - 300) / 50F;
    }

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id(name));
    }
}
