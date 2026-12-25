package gregtech.tool;

import gregtech.registry.GTDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.RegistryLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

/** Has Looting by nature. The better its material, the more. */
public final class ButcheryKnifeItem extends MaterialToolItem {
    public ButcheryKnifeItem() {
        super(ToolTypes.BUTCHERY_KNIFE);
    }

    private static int looting(ItemStack knife) {
        return knife.has(GTDataComponents.TOOL_MATERIALS) ? headQuality(knife) / 2 + 1 : 0;
    }

    @Override
    public int getEnchantmentLevel(ItemStack knife, Holder<Enchantment> enchantment) {
        int level = super.getEnchantmentLevel(knife, enchantment);
        return enchantment.is(Enchantments.LOOTING) ? Math.max(level, looting(knife)) : level;
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack knife, RegistryLookup<Enchantment> lookup) {
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(super.getAllEnchantments(knife, lookup));
        lookup.get(Enchantments.LOOTING).ifPresent(looting -> enchantments.upgrade(looting, looting(knife)));
        return enchantments.toImmutable();
    }

    @Override
    public void appendHoverText(ItemStack knife, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(knife, context, lines, flag);
        if (context.registries() == null || looting(knife) == 0) return;
        context.registries().lookup(Registries.ENCHANTMENT).flatMap(lookup -> lookup.get(Enchantments.LOOTING))
                .ifPresent(looting -> lines.add(Enchantment.getFullname(looting, looting(knife)).copy().withStyle(ChatFormatting.GRAY)));
    }
}
