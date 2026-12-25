package gregtech.suit;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** What a whole suit of armour keeps away. Single pieces do not help. */
public enum Protection {
    RADIATION(EntityType.WITHER, EntityType.IRON_GOLEM),
    HEAT(EntityType.WITHER, EntityType.BLAZE, EntityType.ZOMBIFIED_PIGLIN, EntityType.MAGMA_CUBE, EntityType.GHAST),
    FROST,
    /** Gases, acids and germs. */
    GAS(EntityType.WITHER, EntityType.IRON_GOLEM),
    INSECTS(EntityType.WITHER, EntityType.IRON_GOLEM),
    ELECTRICITY;

    private final TagKey<Item> tag = TagKey.create(Registries.ITEM, GregTech.id("protects_from/" + name().toLowerCase(Locale.ROOT)));
    /** Those that do not need a suit. */
    private final Set<EntityType<?>> immune;

    Protection(EntityType<?>... immune) {
        this.immune = Set.of(immune);
    }

    /** Every piece that keeps this away, {@code gregtech:protects_from/heat} for example. */
    public TagKey<Item> tag() {
        return tag;
    }

    /** Whether this cannot hurt somebody, because of a suit, creative mode or their nature. */
    public boolean covers(LivingEntity wearer) {
        return immune.contains(wearer.getType()) || isWornBy(wearer);
    }

    /** The same without those who are immune by nature. Acid eats golems, although they do not breathe gases. */
    public boolean isWornBy(LivingEntity wearer) {
        if (wearer instanceof Player player && player.hasInfiniteMaterials()) return true;
        return Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
                .allMatch(slot -> wearer.getItemBySlot(slot).is(tag));
    }
}
