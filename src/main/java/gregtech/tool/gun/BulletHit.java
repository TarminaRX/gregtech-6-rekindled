package gregtech.tool.gun;

import com.mojang.authlib.GameProfile;
import gregtech.material.Material;
import gregtech.projectile.Enchanted;
import gregtech.projectile.ProjectileForm;
import gregtech.tool.ToolMaterials;
import gregtech.registry.GTDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.UUID;

/** What a bullet does to whatever it hits. The original's {@code Behavior_Gun.hit}. */
final class BulletHit {
    /** Tool quality of the gun counts half, the weight of the bullet one per 50 kg. */
    private static final float QUALITY_FACTOR = 0.5F;
    private static final float KILOGRAMS_PER_DAMAGE = 50;
    private static final float POWER_PER_SPEED = 5000;
    private static final float MAX_SPEED_FACTOR = 2;
    /** Above this, bullets go through armour. A rifle needs the Power enchantment for that. */
    static final long ARMOUR_PIERCING_POWER = 25000;
    private static final int FIRE_SECONDS_PER_LEVEL = 4;
    private static final double KNOCKBACK_PER_POWER = 50000;
    private static final double KNOCKBACK_LIFT = 0.05;
    private static final int TELEPORT_TRIES = 64;
    private static final Method TELEPORT = teleportMethod();

    private BulletHit() {}

    /** The weight of the bullet makes up for a gun of poor quality. One without a material counts as one of 50 kg. */
    static float massFactor(ProjectileForm form, @Nullable Material material) {
        if (material == null) return 1;
        return (float) material.weightOf(form.form().amount()) / KILOGRAMS_PER_DAMAGE;
    }

    /** Normal damage, before it is halved against players. */
    static float damage(long power, Material gun, float massFactor) {
        float speedFactor = Math.min(MAX_SPEED_FACTOR, power / POWER_PER_SPEED);
        return speedFactor * Math.max(0, gun.toolQuality() * QUALITY_FACTOR + massFactor);
    }

    /**
     * @return whether the bullet stops at the target. Invulnerable things, endermen that get away and those that were hit just before let it
     * pass on
     */
    static boolean hit(ServerLevel level, ItemStack gun, GunType type, ItemStack bullet, Player player, Entity target, long power, Vec3 direction) {
        HolderLookup.Provider registries = level.registryAccess();
        if (target.isInvulnerable()) return false;
        if (target instanceof Player victim && (victim.getAbilities().invulnerable || !player.canHarmPlayer(victim))) return false;
        if (target instanceof EnderMan enderman && !enderman.hasEffect(MobEffects.WEAKNESS) && Enchanted.level(bullet, Enchanted.DISJUNCTION, registries) <= 0) {
            for (int i = 0; i < TELEPORT_TRIES; i++) if (teleport(enderman)) return false;
        }
        if (!(target instanceof LivingEntity || target instanceof EnderDragonPart || target instanceof EndCrystal)) return false;

        Material bulletMaterial = ProjectileForm.projectile(bullet, type.ammo()).orElse(null);
        ToolMaterials materials = gun.get(GTDataComponents.TOOL_MATERIALS);
        Material gunMaterial = materials == null ? gregtech.material.MaterialCatalog.get().material("Steel") : materials.head();
        float damage = damage(power, gunMaterial, massFactor(ProjectileForm.formOf(bullet).orElseThrow(), bulletMaterial));
        int fire = FIRE_SECONDS_PER_LEVEL * (Enchanted.level(gun, Enchantments.FLAME, registries) + Enchanted.level(bullet, Enchantments.FIRE_ASPECT, registries));
        int knockback = Enchanted.level(gun, Enchantments.PUNCH, registries) + Enchanted.level(bullet, Enchantments.KNOCKBACK, registries);
        if (fire > 0) target.igniteForSeconds(fire);

        Player attacker = player;
        boolean againstPlayer = target instanceof Player;
        if (!againstPlayer && Enchanted.level(bullet, Enchantments.LOOTING, registries) > 0) {
            // Looting works through whoever holds the bullet, so somebody has to.
            attacker = FakePlayerFactory.get(level, new GameProfile(new UUID(0, 0), player.getName().getString()));
            attacker.setItemInHand(InteractionHand.MAIN_HAND, bullet.copy());
            attacker.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        }
        var damageType = registries.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(power > ARMOUR_PIERCING_POWER ? BulletDamage.PIERCING_BULLET : BulletDamage.BULLET);
        BulletDamage source = new BulletDamage(damageType, attacker, player, bulletMaterial);
        float magicDamage = target instanceof LivingEntity ? EnchantmentHelper.modifyDamage(level, bullet, target, source, 0)
                : target instanceof EnderDragonPart ? Enchanted.level(bullet, Enchanted.DISJUNCTION, registries) : 0;
        if (againstPlayer) {
            // Guns are quite overkill against players otherwise.
            damage /= 2;
            magicDamage /= 2;
        } else {
            // Bigger bullets carry their enchantments further, but not against players.
            magicDamage *= type.magic();
        }

        if (target.hurt(source, damage + magicDamage)) {
            if (target instanceof LivingEntity living) living.invulnerableTime = 20;
            if (target instanceof Creeper creeper && fire > 0) creeper.ignite();
            if (knockback > 0) {
                target.push(direction.x * knockback * power / KNOCKBACK_PER_POWER, KNOCKBACK_LIFT, direction.z * knockback * power / KNOCKBACK_PER_POWER);
                target.hurtMarked = true;
            }
            if (target instanceof LivingEntity living) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, living, source, bullet);
            if (target instanceof Player && player instanceof ServerPlayer shooter) {
                shooter.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.ARROW_HIT_PLAYER, 0));
            }
            if (magicDamage > 0) player.magicCrit(target);
            return true;
        }
        // It was untouchable for a moment, so the bullet flies on to whatever is behind.
        return target.invulnerableTime <= 0;
    }

    /** Mojang's names are those of the running game, too. */
    private static Method teleportMethod() {
        try {
            Method method = EnderMan.class.getDeclaredMethod("teleport");
            method.setAccessible(true);
            return method;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("Endermen cannot teleport", e);
        }
    }

    private static boolean teleport(EnderMan enderman) {
        try {
            return (boolean) TELEPORT.invoke(enderman);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Endermen cannot teleport", e);
        }
    }
}
