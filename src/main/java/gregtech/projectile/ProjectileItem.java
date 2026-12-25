package gregtech.projectile;

import gregtech.item.MaterialItem;
import gregtech.material.Material;
import gregtech.material.MaterialEnchantments;
import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.material.MaterialEnchantments.Use;
import gregtech.material.MaterialForm;
import gregtech.tool.ToolEnchantments;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

/** An arrow or bullet. It has the enchantments its material gives to ammunition, however it was made, like tools do. */
public class ProjectileItem extends MaterialItem {
    private static final String LOOTING = "minecraft:looting";

    private final List<Leveled> enchantments;

    public ProjectileItem(ProjectileForm projectile, MaterialForm form, Material material) {
        super(form, material);
        this.enchantments = MaterialEnchantments.of(material, Use.AMMO).stream().map(given -> given.id().equals(LOOTING)
                ? new Leveled(LOOTING, given.level() * projectile.lootingMultiplier()) : given).toList();
    }

    @Override
    public int getEnchantmentLevel(ItemStack stack, Holder<Enchantment> enchantment) {
        int stored = super.getEnchantmentLevel(stack, enchantment);
        return stored > 0 ? stored : ToolEnchantments.levelOf(enchantments, enchantment);
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, RegistryLookup<Enchantment> lookup) {
        return ToolEnchantments.combine(enchantments, super.getAllEnchantments(stack, lookup), lookup);
    }

    /** The original never lets its material items shine. */
    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /** What the material gives, in the original's order. */
    public List<Leveled> materialEnchantments() {
        return enchantments;
    }
}
