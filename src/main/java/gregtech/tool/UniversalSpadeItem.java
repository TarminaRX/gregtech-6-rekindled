package gregtech.tool;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** A crowbar that blocks take for a shovel as well. */
public final class UniversalSpadeItem extends CrowbarItem {
    private static final long WEAR_AS_SHOVEL = 100;

    public UniversalSpadeItem() {
        super(ToolTypes.UNIVERSAL_SPADE);
    }

    @Override
    public ToolProperties usedAs() {
        return ToolTypes.CROWBAR;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        InteractionResult result = super.onItemUseFirst(tool, context);
        if (result != InteractionResult.PASS || context.getLevel().isClientSide || context.getPlayer() == null
                || !(context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof ToolTarget block)) return result;
        return useOnTarget(tool, context, block, ToolTypes.SHOVEL, WEAR_AS_SHOVEL);
    }
}
