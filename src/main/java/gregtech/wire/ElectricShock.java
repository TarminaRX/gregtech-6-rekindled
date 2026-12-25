package gregtech.wire;

import gregtech.GregTech;
import gregtech.energy.VoltageTier;
import gregtech.suit.Protection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What a bare wire does to whoever touches it. */
final class ElectricShock {
    private static final ResourceKey<DamageType> ELECTRICITY =
            ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("electricity"));
    private static final int DAMAGE_PER_TIER = 4;

    private ElectricShock() {}

    /** @param power what goes through the wire, in EU per tick. Up to 8 of them cannot be felt */
    static void apply(Entity entity, long power) {
        int damage = VoltageTier.atLeast(power) * DAMAGE_PER_TIER;
        if (damage > 0 && entity instanceof LivingEntity living && living.isAlive() && !Protection.ELECTRICITY.covers(living)) {
            living.hurt(living.damageSources().source(ELECTRICITY), damage);
        }
    }
}
