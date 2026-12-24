package gregtech.fluid;

import gregtech.registry.GTFluids;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.function.Consumer;

/** The bottles with vanilla potions, which are fluids in the original. */
final class PotionFluids {
    private static final int BOTTLE = 250;

    /**
     * One kind of potion.
     *
     * @param name what the original calls it in {@code potion.<name>}
     */
    private record Kind(String name, Holder<Potion> normal, Holder<Potion> lasting, Holder<Potion> strong) {}

    /** Null where a kind had no lasting or strong version in 1.7.10. */
    private static final List<Kind> KINDS = List.of(
            new Kind("regen", Potions.REGENERATION, Potions.LONG_REGENERATION, Potions.STRONG_REGENERATION),
            new Kind("speed", Potions.SWIFTNESS, Potions.LONG_SWIFTNESS, Potions.STRONG_SWIFTNESS),
            new Kind("fireresistance", Potions.FIRE_RESISTANCE, Potions.LONG_FIRE_RESISTANCE, null),
            new Kind("poison", Potions.POISON, Potions.LONG_POISON, Potions.STRONG_POISON),
            new Kind("health", Potions.HEALING, null, Potions.STRONG_HEALING),
            new Kind("nightvision", Potions.NIGHT_VISION, Potions.LONG_NIGHT_VISION, null),
            new Kind("weakness", Potions.WEAKNESS, Potions.LONG_WEAKNESS, null),
            new Kind("strength", Potions.STRENGTH, Potions.LONG_STRENGTH, Potions.STRONG_STRENGTH),
            new Kind("slowness", Potions.SLOWNESS, Potions.LONG_SLOWNESS, null),
            new Kind("jump", Potions.LEAPING, null, Potions.STRONG_LEAPING),
            new Kind("damage", Potions.HARMING, null, Potions.STRONG_HARMING),
            new Kind("waterbreathing", Potions.WATER_BREATHING, Potions.LONG_WATER_BREATHING, null),
            new Kind("invisibility", Potions.INVISIBILITY, Potions.LONG_INVISIBILITY, null));

    private PotionFluids() {}

    static void addTo(Consumer<FixedContainer> containers) {
        containers.accept(new FixedContainer(Items.GLASS_BOTTLE, bottle(Items.POTION, Potions.WATER), Fluids.WATER, BOTTLE));
        add(containers, "awkward", Potions.AWKWARD);
        add(containers, "thick", Potions.THICK);
        add(containers, "mundane", Potions.MUNDANE);
        for (Kind kind : KINDS) {
            addWithSplash(containers, kind.name, kind.normal);
            addWithSplash(containers, kind.name + ".long", kind.lasting);
            addWithSplash(containers, kind.name + ".strong", kind.strong);
        }
        // There is no fluid of its own for the long one.
        addWithSplash(containers, "jump", Potions.LONG_LEAPING);
    }

    private static void addWithSplash(Consumer<FixedContainer> containers, String name, Holder<Potion> potion) {
        if (potion == null) return;
        add(containers, name, potion);
        containers.accept(new FixedContainer(Items.GLASS_BOTTLE, bottle(Items.SPLASH_POTION, potion),
                GTFluids.get("potion." + name + ".splash"), BOTTLE));
    }

    private static void add(Consumer<FixedContainer> containers, String name, Holder<Potion> potion) {
        containers.accept(new FixedContainer(
                Items.GLASS_BOTTLE, bottle(Items.POTION, potion), GTFluids.get("potion." + name), BOTTLE));
    }

    private static ItemStack bottle(Item item, Holder<Potion> potion) {
        return PotionContents.createItemStack(item, potion);
    }
}
