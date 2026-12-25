package gregtech.suit;

import gregtech.GregTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

import java.util.Locale;
import java.util.stream.Stream;

/** What a whole suit of armour keeps away. Single pieces do not help. */
public enum Protection {
    RADIATION, HEAT, FROST, GAS, INSECTS, ELECTRICITY;

    private final TagKey<Item> tag = TagKey.create(Registries.ITEM, GregTech.id("protects_from/" + name().toLowerCase(Locale.ROOT)));

    /** Every piece that keeps this away, {@code gregtech:protects_from/heat} for example. */
    public TagKey<Item> tag() {
        return tag;
    }

    public boolean covers(LivingEntity wearer) {
        return Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)
                .allMatch(slot -> wearer.getItemBySlot(slot).is(tag));
    }
}
