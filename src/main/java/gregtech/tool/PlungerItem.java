package gregtech.tool;

import gregtech.machine.GTItemAbilities;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.ItemAbility;

/** Throws away what is in pipes, tanks and machines. */
public final class PlungerItem extends MaterialToolItem {
    public PlungerItem() {
        super(ToolTypes.PLUNGER);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        InteractionResult result = super.onItemUseFirst(tool, context);
        if (result != InteractionResult.PASS || context.getLevel().isClientSide || context.getPlayer() == null) return result;
        BlockEntity block = context.getLevel().getBlockEntity(context.getClickedPos());
        if (block == null) return InteractionResult.PASS;
        long emptied = Plunging.empty(block);
        if (emptied > 0) {
            ToolUse.wear(tool, emptied, context.getPlayer());
        } else {
            if (!Plunging.drainAnything(block)) return InteractionResult.PASS;
            ToolWear.addAndBreak(tool, properties().wear().perConversion(), context.getPlayer());
        }
        playUseSound(context.getLevel(), context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canPerformAction(ItemStack tool, ItemAbility ability) {
        return ability == GTItemAbilities.PLUNGE || super.canPerformAction(tool, ability);
    }
}
