package gregtech.machine;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Burns from touching something hot. Unlike fire, this does not set anyone alight. */
public final class HeatDamage {
    private static final ResourceKey<DamageType> HEAT = ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("heat"));

    private HeatDamage() {}

    public static void apply(Entity entity, float damage) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive()) return;
        if (living.getType() == EntityType.BLAZE || living.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
        living.hurt(living.damageSources().source(HEAT), damage);
    }
}
