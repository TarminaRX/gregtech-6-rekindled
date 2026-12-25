package gregtech.projectile;

import gregtech.GregTech;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Levels of enchantments on guns and their ammunition, including those that only this mod adds. */
public final class Enchanted {
    /** The original's "Disjunction", which hurts things of the End. Agent E adds it. */
    public static final ResourceKey<Enchantment> DISJUNCTION = ResourceKey.create(Registries.ENCHANTMENT, GregTech.id("disjunction"));

    private Enchanted() {}

    /** 0 if the enchantment does not exist, as may happen with those of this mod. */
    public static int level(ItemStack stack, ResourceKey<Enchantment> key, HolderLookup.Provider registries) {
        if (stack.isEmpty()) return 0;
        return registries.lookup(Registries.ENCHANTMENT).flatMap(enchantments -> enchantments.get(key))
                .map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack)).orElse(0);
    }
}
