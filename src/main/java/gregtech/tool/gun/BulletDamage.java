package gregtech.tool.gun;

import gregtech.GregTech;
import gregtech.material.Material;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Being shot. The death message names the real shooter and the material of the bullet, even when the damage comes from someone holding
 * the bullet so that its looting counts.
 */
final class BulletDamage extends DamageSource {
    static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("bullet"));
    /** Faster bullets go through armour. */
    static final ResourceKey<DamageType> PIERCING_BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("piercing_bullet"));

    private final Player shooter;
    private final @Nullable Material material;

    BulletDamage(Holder<DamageType> type, Entity attacker, Player shooter, @Nullable Material material) {
        super(type, attacker, attacker);
        this.shooter = shooter;
        this.material = material;
    }

    @Override
    public Component getLocalizedDeathMessage(LivingEntity victim) {
        String key = "death.attack.gregtech.bullet";
        if (material == null) return Component.translatable(key, victim.getDisplayName(), shooter.getDisplayName());
        return Component.translatable(key + ".material", victim.getDisplayName(), shooter.getDisplayName(), material.displayName());
    }
}
