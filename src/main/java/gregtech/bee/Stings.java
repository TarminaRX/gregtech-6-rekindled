package gregtech.bee;

import gregtech.GregTech;
import gregtech.suit.Protection;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;

/** Bumblebees defend their hive. Armour does not help, but a whole suit against insects does. */
public final class Stings {
    public static final ResourceKey<DamageType> STING = damageType("bumble");
    /** Those from the Nether. */
    public static final ResourceKey<DamageType> FIERY_STING = damageType("fiery_bumble");
    private static final int BURNING_SECONDS = 10;

    private Stings() {}

    private static ResourceKey<DamageType> damageType(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id(name));
    }

    /** @return whether it hurt */
    public static boolean sting(LivingEntity target, BeeKind kind) {
        if (isSafe(target)) return false;
        int strength = kind.level() + 1;
        return switch (kind.family()) {
            case SHROOM -> false;
            case NETHER -> {
                if (isSkeleton(target) || target.getType() == EntityType.IRON_GOLEM || !hurt(target, FIERY_STING, 2 * strength)) yield false;
                target.igniteForSeconds(BURNING_SECONDS * strength);
                yield true;
            }
            // Soldiers protect their owner and attack everything else, even skeletons.
            case MILITARY, PYRO, CRYO, AERO, TERA -> !(target instanceof Player) && hurt(target, STING, 10 * strength);
            case JUNGLE -> isSoft(target) && hurt(target, STING, 4 * strength);
            case SANDY -> isSoft(target) && hurt(target, STING, 2 * strength);
            default -> isSoft(target) && hurt(target, STING, strength);
        };
    }

    private static boolean isSafe(LivingEntity target) {
        return target instanceof Player player && player.getAbilities().instabuild || target.getType() == EntityType.WITHER
                || target.getType() == EntityType.IRON_GOLEM || Protection.INSECTS.covers(target);
    }

    private static boolean isSoft(LivingEntity target) {
        return !isSkeleton(target) && target.getType() != EntityType.SNOW_GOLEM && target.getType() != EntityType.IRON_GOLEM;
    }

    private static boolean isSkeleton(LivingEntity target) {
        return target instanceof AbstractSkeleton || target.getType() == EntityType.SKELETON_HORSE;
    }

    private static boolean hurt(LivingEntity target, ResourceKey<DamageType> type, int damage) {
        return target.hurt(target.damageSources().source(type), damage);
    }
}
