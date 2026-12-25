package gregtech.material;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.List;

/**
 * Placeholder of agent G for the class that agent E builds, with exactly the agreed signatures. E's version replaces it in the merge;
 * until then no material gives anything.
 */
public final class MaterialEnchantments {
    public enum Use { TOOL, WEAPON, AMMO, RANGED, FISHING, ARMOR }

    public record Entry(ResourceKey<Enchantment> enchantment, int level) {}

    private MaterialEnchantments() {}

    public static void apply(ItemStack stack, Material material, Use use, HolderLookup.Provider registries) {}

    public static List<Entry> of(Material material, Use use) {
        return List.of();
    }
}
