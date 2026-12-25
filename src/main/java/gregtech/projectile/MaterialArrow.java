package gregtech.projectile;

import com.mojang.authlib.GameProfile;
import gregtech.material.Material;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * An arrow of a material, shot from a bow or a dispenser, or by a skeleton. The original's {@code EntityArrow_Material}.
 *
 * <p>It hurts more the better its head is as a tool, and the enchantments of the material work as if it were the weapon. It flies like
 * a vanilla arrow, but slows down less in water and stays for two and a half minutes, wherever it is.
 */
public class MaterialArrow extends AbstractArrow {
    /** In ticks, counted from when it was shot or last fell out of a block. */
    static final int LIFETIME = 3000;
    private static final float WATER_INERTIA = 0.8F;
    private static final double KNOCKBACK_PER_LEVEL = 0.6000000238418579;
    private static final int BURNING_SECONDS = 5;
    private static final int FIRE_ASPECT_SECONDS = 4;
    /** Fire Aspect above this sets the block it lands on alight. */
    private static final int FIRE_ASPECT_FOR_BLOCKS = 2;

    private int ticksAlive;

    public MaterialArrow(EntityType<? extends MaterialArrow> type, Level level) {
        super(type, level);
    }

    /** Shot by someone, who may have used a weapon. */
    public MaterialArrow(Level level, LivingEntity owner, ItemStack arrow, @Nullable ItemStack weapon) {
        super(Projectiles.ARROW.get(), owner, level, arrow.copyWithCount(1), weapon);
    }

    /** Shot from a dispenser. */
    public MaterialArrow(Level level, double x, double y, double z, ItemStack arrow) {
        super(Projectiles.ARROW.get(), x, y, z, level, arrow.copyWithCount(1), null);
    }

    /** Takes over everything from an arrow of vanilla but what it is made of. */
    public static MaterialArrow replacing(AbstractArrow arrow, ItemStack material) {
        MaterialArrow replacement = new MaterialArrow(Projectiles.ARROW.get(), arrow.level());
        CompoundTag data = arrow.saveWithoutId(new CompoundTag());
        data.remove("UUID");
        replacement.load(data);
        replacement.setOwner(arrow.getOwner());
        replacement.setPickupItemStack(material.copyWithCount(1));
        return replacement;
    }

    public ItemStack arrowItem() {
        return getPickupItemStackOrigin();
    }

    /** The material of its head, if it still has its own. */
    private @Nullable Material material() {
        return ProjectileForm.projectile(getPickupItemStackOrigin(), ProjectileKind.ARROW).orElse(null);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    public void tick() {
        // One that lost its item, such as one of an older version, is gone.
        if (!level().isClientSide && material() == null) {
            discard();
            return;
        }
        if (ticksAlive++ == LIFETIME) {
            discard();
            return;
        }
        super.tick();
    }

    /** Its own lifetime counts instead, see {@link #tick}. */
    @Override
    protected void tickDespawn() {}

    @Override
    protected float getWaterInertia() {
        return WATER_INERTIA;
    }

    /**
     * Normal damage rounds up, as in vanilla, after the head has added its tool quality above 1. A critical hit adds up to half of it at
     * random, and the enchantments of the arrow come on top.
     */
    static int normalDamage(double speed, double baseDamage, @Nullable Material head) {
        double quality = head == null ? 0 : Math.max(0, head.toolQuality() - 1);
        return Mth.ceil((float) (speed * (baseDamage + quality)));
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(level() instanceof ServerLevel level)) return;
        Entity target = result.getEntity();
        Entity owner = getOwner();
        Entity shooter = owner == null ? this : owner;
        ItemStack arrow = getPickupItemStackOrigin();
        HolderLookup.Provider registries = level.registryAccess();
        if (target instanceof Player player && (player.getAbilities().invulnerable || owner instanceof Player attacker && !attacker.canHarmPlayer(player))) return;

        int fireAspect = Enchanted.level(arrow, Enchantments.FIRE_ASPECT, registries);
        int fire = (isOnFire() ? BURNING_SECONDS : 0) + FIRE_ASPECT_SECONDS * fireAspect;
        if (fire > 0 && !(target instanceof EnderMan)) target.igniteForSeconds(fire);

        // Looting works through whoever holds the arrow, so somebody has to.
        if (!(target instanceof Player) && Enchanted.level(arrow, Enchantments.LOOTING, registries) > 0) {
            String name = owner instanceof LivingEntity living ? living.getName().getString() : "Arrow";
            Player holder = FakePlayerFactory.get(level, new GameProfile(new UUID(0, 0), name));
            holder.setItemInHand(InteractionHand.MAIN_HAND, arrow.copy());
            shooter = holder;
        }
        DamageSource source = damageSources().arrow(this, shooter);

        double baseDamage = getBaseDamage();
        ItemStack weapon = getWeaponItem();
        if (weapon != null) baseDamage = EnchantmentHelper.modifyDamage(level, weapon, target, source, (float) baseDamage);
        int damage = normalDamage(getDeltaMovement().length(), baseDamage, material());
        if (isCritArrow()) damage += random.nextInt(damage / 2 + 2);
        float magicDamage = EnchantmentHelper.modifyDamage(level, arrow, target, source, 0);
        int knockback = Enchanted.level(arrow, Enchantments.KNOCKBACK, registries)
                + (weapon == null ? 0 : (int) EnchantmentHelper.modifyKnockback(level, weapon, target, source, 0));

        if (owner instanceof LivingEntity living) living.setLastHurtMob(target);
        if (damage + magicDamage > 0 && target.hurt(source, damage + magicDamage)) {
            if (target instanceof LivingEntity living) {
                boolean ignitesCreeper = fireAspect > 0;
                if (living instanceof Creeper creeper && ignitesCreeper) creeper.ignite();
                living.setArrowCount(living.getArrowCount() + 1);
                double horizontal = getDeltaMovement().horizontalDistance();
                if (knockback > 0 && horizontal > 0) {
                    living.push(getDeltaMovement().x * knockback * KNOCKBACK_PER_LEVEL / horizontal, 0.1,
                            getDeltaMovement().z * knockback * KNOCKBACK_PER_LEVEL / horizontal);
                }
                EnchantmentHelper.doPostAttackEffectsWithItemSource(level, living, source, arrow);
                if (living != owner && living instanceof Player && owner instanceof ServerPlayer player && !isSilent()) {
                    player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.ARROW_HIT_PLAYER, 0));
                }
            }
            if (owner instanceof Player player && magicDamage > 0) player.magicCrit(target);
            if (!(target instanceof EnderMan enderman) || enderman.hasEffect(MobEffects.WEAKNESS)) {
                if (fire > 0) target.igniteForSeconds(fire);
                playSound(SoundEvents.ARROW_HIT, 1, 1.2F / (random.nextFloat() * 0.2F + 0.9F));
                discard();
            }
        } else {
            setDeltaMovement(getDeltaMovement().scale(-0.1));
            setYRot(getYRot() + 180);
            yRotO += 180;
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel level && Enchanted.level(getPickupItemStackOrigin(), Enchantments.FIRE_ASPECT, level.registryAccess()) > FIRE_ASPECT_FOR_BLOCKS) {
            Ignition.burn(level, result.getBlockPos(), true, false);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag data) {
        super.addAdditionalSaveData(data);
        data.putShort("gt.alive", (short) ticksAlive);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag data) {
        super.readAdditionalSaveData(data);
        ticksAlive = data.getShort("gt.alive");
    }
}
