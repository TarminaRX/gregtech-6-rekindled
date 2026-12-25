package gregtech.tool;

import gregtech.material.MaterialEnchantments.Leveled;
import gregtech.registry.GTDataComponents;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Has Looting by nature. The better its material, the more. */
public final class ButcheryKnifeItem extends MaterialToolItem {
    private static final String LOOTING = "minecraft:looting";

    public ButcheryKnifeItem() {
        super(ToolTypes.BUTCHERY_KNIFE);
    }

    @Override
    protected List<Leveled> ownEnchantments(ItemStack knife) {
        return knife.has(GTDataComponents.TOOL_MATERIALS) ? List.of(new Leveled(LOOTING, headQuality(knife) / 2 + 1)) : List.of();
    }
}
