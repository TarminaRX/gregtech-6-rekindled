package gregtech.machine.reactor;

import gregtech.GregTech;
import gregtech.machine.crucible.ItemContents;
import gregtech.material.Material;
import gregtech.registry.GTDataComponents;
import gregtech.registry.GTReactors;
import gregtech.tool.ToolMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;

/**
 * What radiation does to creatures. Players collect a dose that never goes away by itself, see {@link RadiationSickness}.
 * All others get ill at once.
 */
public final class Radiation {
    /** Whoever wears four pieces of these is safe. */
    public static final TagKey<Item> SUITS = TagKey.create(Registries.ITEM, GregTech.id("hazmat_suits/radiation"));
    /** The most that a player can collect. */
    public static final int HIGHEST_DOSE = 127;

    private static final int LEVEL_PER_STRENGTH = 10;
    private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    /** How strongly materials radiate. All other isotopes are harmless in the original. */
    private static final Map<String, Integer> LEVELS = Map.ofEntries(Map.entry("Cyanite", 1), Map.entry("Yellorium", 1), Map.entry("Blutonium", 2),
            Map.entry("Ludicrite", 4), Map.entry("Plutonium", 1), Map.entry("Uranium235", 2), Map.entry("Cobalt60", 2), Map.entry("Plutonium241", 3),
            Map.entry("Plutonium243", 3), Map.entry("Astatine", 4), Map.entry("Americium241", 4), Map.entry("NaquadahEnriched", 4),
            Map.entry("Naquadria", 5), Map.entry("CosmicNeutronium", 10));

    /** @param ticks how long it lasts for level and amount 1 */
    private record Illness(Holder<MobEffect> effect, int ticks) {}

    private static final List<Illness> ILLNESSES = List.of(new Illness(MobEffects.MOVEMENT_SLOWDOWN, 140), new Illness(MobEffects.DIG_SLOWDOWN, 150),
            new Illness(MobEffects.CONFUSION, 130), new Illness(MobEffects.WEAKNESS, 150), new Illness(MobEffects.HUNGER, 130), new Illness(MobEffects.WITHER, 130));
    private static final int STRONGEST_ILLNESS = 5;

    private Radiation() {}

    /** All radioactive materials with their level. */
    public static Map<String, Integer> levels() {
        return LEVELS;
    }

    /** How strongly one piece of an item radiates, or 0. Reactor rods are shielded. */
    public static int levelOf(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        ToolMaterials tool = stack.get(GTDataComponents.TOOL_MATERIALS);
        String material = tool != null ? tool.head().name() : ItemContents.formOf(stack).map(form -> form.material().name())
                .orElseGet(() -> ItemContents.of(stack).filter(contents -> !contents.isEmpty()).map(contents -> contents.getFirst().material()).orElse(""));
        return levelOf(material);
    }

    public static int levelOf(Material material) {
        return levelOf(material.name());
    }

    private static int levelOf(String material) {
        return LEVELS.getOrDefault(material, 0);
    }

    /** @return whether it can do anything to this creature. The dead, spiders and people in full protection do not mind */
    public static boolean apply(Entity entity, int level, int amount) {
        if (level <= 0 || amount <= 0 || !(entity instanceof LivingEntity living) || !living.isAlive()) return false;
        if (living.getType().is(EntityTypeTags.UNDEAD) || living.getType().is(EntityTypeTags.ARTHROPOD) || isProtected(living)) return false;
        if (living instanceof Player player) {
            changeDose(player, (long) level * amount);
            return true;
        }
        int amplifier = (int) Math.min(STRONGEST_ILLNESS, 5L * level / 7);
        for (Illness illness : ILLNESSES) {
            MobEffectInstance earlier = living.getEffect(illness.effect);
            long ticks = (long) level * illness.ticks * amount + (earlier == null ? 0 : Math.max(0, earlier.getDuration()));
            living.addEffect(new MobEffectInstance(illness.effect, (int) Math.min(Integer.MAX_VALUE, ticks), amplifier));
        }
        return true;
    }

    /** Adds to what a player has collected, or takes away from it. Suits do not help against what one eats. */
    public static void changeDose(Player player, long change) {
        if (change != 0) player.setData(GTReactors.RADIATION_DOSE, Math.clamp(player.getData(GTReactors.RADIATION_DOSE) + change, 0, HIGHEST_DOSE));
    }

    public static boolean isProtected(LivingEntity entity) {
        return ARMOR.stream().allMatch(slot -> entity.getItemBySlot(slot).is(SUITS));
    }

    /**
     * Radiates in all directions. Nothing stops it but distance: every block takes one away.
     *
     * @param strength right at its source
     * @param range    how far it goes at most in the directions of the compass
     */
    static void spread(ServerLevel level, BlockPos source, int strength, int range) {
        if (strength <= 0) return;
        AABB area = new AABB(source).inflate(Math.min(strength, range));
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (Math.abs(source.getX() - entity.getX()) > range || Math.abs(source.getZ() - entity.getZ()) > range) continue;
            int left = (int) (strength - Math.sqrt(entity.distanceToSqr(source.getX(), source.getY(), source.getZ())));
            if (left > 0) apply(entity, Math.ceilDiv(left, LEVEL_PER_STRENGTH), left);
        }
    }
}
