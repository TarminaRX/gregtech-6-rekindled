package gregtech.machine;

import gregtech.GregTech;
import gregtech.suit.Protection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;

/** What acid does to creatures. It also poisons them, longer each time. */
public final class ChemicalDamage {
    private static final ResourceKey<DamageType> CHEMICAL =
            ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("chemical"));
    private static final int POISON_TICKS_PER_DAMAGE = 100;
    private static final int SHORTEST_POISON = 20;

    private ChemicalDamage() {}

    /** @return whether it can hurt this at all; skeletons have nothing left to lose */
    public static boolean apply(Entity entity, float damage) {
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living instanceof AbstractSkeleton || Protection.GAS.isWornBy(living)) return false;
        living.hurt(living.damageSources().source(CHEMICAL), damage);
        MobEffectInstance earlier = living.getEffect(MobEffects.POISON);
        int duration = (int) (damage * POISON_TICKS_PER_DAMAGE) + (earlier == null ? 0 : earlier.getDuration());
        living.addEffect(new MobEffectInstance(MobEffects.POISON, Math.max(SHORTEST_POISON, duration), 1));
        return true;
    }
}
