package gregtech.block.misc;

import gregtech.GregTech;
import gregtech.material.Material;
import gregtech.material.MaterialCatalog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** What spikes are made of, and whom that hurts how much. */
public enum SpikeType {
    STEEL("steel", "Steel", "AnyIronSteel", "sharp", 0, 5, List.of("average", "not_skeletons_slimes_golems"), entity -> isHard(entity) || entity instanceof Slime),
    TITANIUM("titanium", "Titanium", "Titanium", "sharp", 8, 10, List.of("large"), entity -> false),
    BLUE_STEEL("blue_steel", "Blue Steel", "AnyBlueSteel", "steel", 0, 8, List.of("above_average", "not_golems"), entity -> entity instanceof IronGolem),
    RED_STEEL("red_steel", "Red Steel", "AnyRedSteel", "steel", 8, 8, List.of("above_average", "not_golems"), entity -> entity instanceof IronGolem),
    TUNGSTENSTEEL("tungstensteel", "Tungstensteel", "Tungstensteel", "super", 0, 15, List.of("huge"), entity -> false),
    ADAMANTIUM("adamantium", "Adamantium", "Adamantium", "super", 8, 50, List.of("absurd"), entity -> false),
    COPPER("copper", "Copper", "AnyCopper", "metal", 0, 2, List.of("slimes", "low_else", "not_skeletons_golems"), SpikeType::isHard),
    LEAD("lead", "Lead", "Lead", "metal", 8, 2, List.of("arthropods", "low_else", "not_skeletons_slimes_golems"), entity -> isHard(entity) || entity instanceof Slime),
    GOLD("gold", "Gold", "Gold", "fancy", 0, 2, List.of("undead", "low_else", "not_slimes_golems"), entity -> isHard(entity) || entity instanceof Slime),
    SILVER("silver", "Silver", "Silver", "fancy", 8, 2, List.of("ender", "low_else", "not_skeletons_slimes_golems"), entity -> isHard(entity) || entity instanceof Slime);

    private static final ResourceKey<DamageType> SPIKE = ResourceKey.create(Registries.DAMAGE_TYPE, GregTech.id("spike"));
    /** What a metal does to those it was made for. */
    private static final float FAVOURITE_DAMAGE = 20;
    /** Beasts of other mods. */
    private static final Pattern WERE_CREATURES = Pattern.compile("wwolf|yeti|villagerwere|wolfman|werewolf|alphawolf|tamewere|minotaur");
    private static final String SPECIAL_VICTIM = "Bear989Sr";

    private final String path;
    private final String displayName;
    private final String material;
    private final String originalBlock;
    private final int originalMeta;
    private final float damage;
    private final List<String> tooltips;
    private final Predicate<LivingEntity> immune;

    SpikeType(String path, String displayName, String material, String originalBlock, int originalMeta, float damage, List<String> tooltips, Predicate<LivingEntity> immune) {
        this.path = path;
        this.displayName = displayName;
        this.material = material;
        this.originalBlock = originalBlock;
        this.originalMeta = originalMeta;
        this.damage = damage;
        this.tooltips = tooltips;
        this.immune = immune;
    }

    private static boolean isHard(LivingEntity entity) {
        return entity instanceof AbstractSkeleton || entity instanceof IronGolem;
    }

    public String path() {
        return path;
    }

    public String displayName() {
        return displayName;
    }

    /** May stand for a group, such as any kind of steel. */
    public Material material() {
        return MaterialCatalog.get().material(material);
    }

    public String originalId() {
        return "gregtech:gt.block.spikes." + originalBlock;
    }

    /** The damage value of the spikes on a wall. */
    public int originalMeta() {
        return originalMeta;
    }

    public List<String> tooltips() {
        return tooltips;
    }

    /** What whoever touches spikes on a wall suffers. */
    public float damageTo(LivingEntity entity) {
        if (isFavourite(entity)) return FAVOURITE_DAMAGE;
        return immune.test(entity) ? 0 : damage;
    }

    /** These suffer even if others of their kind do not, such as skeletons on gold. */
    private boolean isFavourite(LivingEntity entity) {
        return switch (this) {
            case COPPER -> isNamed(entity, "slime") || entity instanceof Slime;
            case LEAD -> entity.getType().is(EntityTypeTags.ARTHROPOD);
            case GOLD -> entity.getType().is(EntityTypeTags.UNDEAD);
            case SILVER -> isNamed(entity, "ender") && !(entity instanceof EnderDragon) || isWereCreature(entity);
            default -> false;
        };
    }

    private static boolean isWereCreature(LivingEntity entity) {
        if (entity instanceof Player player) return SPECIAL_VICTIM.equalsIgnoreCase(player.getGameProfile().getName());
        return WERE_CREATURES.matcher(nameOf(entity.getType())).find();
    }

    private static boolean isNamed(LivingEntity entity, String part) {
        return nameOf(entity.getType()).contains(part);
    }

    private static String nameOf(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath().replace("_", "");
    }

    void hurt(Entity entity, float share) {
        if (entity.level().isClientSide || !(entity instanceof LivingEntity living)) return;
        float amount = damageTo(living) * share;
        if (amount > 0) living.hurt(living.damageSources().source(SPIKE), amount);
    }

    boolean canBeDestroyedBy(Entity entity) {
        return switch (this) {
            case ADAMANTIUM -> !(entity instanceof WitherBoss || entity instanceof EnderDragon);
            case GOLD -> !(entity instanceof WitherBoss);
            case SILVER -> !(entity instanceof EnderDragon);
            default -> true;
        };
    }
}
