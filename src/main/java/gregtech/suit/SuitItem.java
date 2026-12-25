package gregtech.suit;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** One piece of a suit. It is hardly armour, cannot be repaired and takes no enchantments. */
public final class SuitItem extends ArmorItem {
    public static final int DURABILITY = 128;

    private final SuitKind kind;

    public SuitItem(SuitKind kind, Holder<ArmorMaterial> material, Type piece) {
        super(material, piece, new Properties().durability(DURABILITY));
        this.kind = kind;
    }

    public static String tooltipKey(SuitKind kind) {
        return "tooltip.gregtech." + kind.path();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(stack.getMaxDamage() - stack.getDamageValue() + " / " + stack.getMaxDamage()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(tooltipKey(kind)).withStyle(ChatFormatting.GRAY));
    }
}
