package gregtech.block.explosive;

import gregtech.GregTech;
import gregtech.tool.ToolUse;
import gregtech.tool.electric.ElectricToolItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** An electric drill makes a hole and sinks a stick from the inventory into it. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class DynamiteDrilling {
    private static final String DRILL = "hand_drill_lv";
    private static final long EFFORT = 100;

    private DynamiteDrilling() {}

    @SubscribeEvent
    static void drill(PlayerInteractEvent.RightClickBlock event) {
        ItemStack tool = event.getItemStack();
        Player player = event.getEntity();
        if (!(tool.getItem() instanceof ElectricToolItem drill) || !drill.type().path().equals(DRILL) || !drill.isUsable(tool)) return;
        Level level = event.getLevel();
        if (level.isClientSide || event.getFace() == null || !player.mayUseItemAt(event.getPos(), event.getFace(), tool)) return;
        if (!DynamiteBlock.canHold(level, event.getPos()) || !sinkFirst(event)) return;
        if (!player.hasInfiniteMaterials()) ToolUse.wear(tool, EFFORT, player);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    /** Looks from the last slot to the first. */
    private static boolean sinkFirst(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        NonNullList<ItemStack> slots = player.getInventory().items;
        for (int slot = slots.size() - 1; slot >= 0; slot--) {
            ItemStack sticks = slots.get(slot);
            if (!(sticks.getItem() instanceof DynamiteItem)) continue;
            // The game itself puts this into the block.
            ItemStack stick = sticks.copyWithCount(1);
            stick.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(DynamiteBlock.SUNK, true));
            if (!stick.useOn(new UseOnContext(event.getLevel(), player, event.getHand(), stick, event.getHitVec())).consumesAction()) continue;
            sticks.consume(1, player);
            return true;
        }
        return false;
    }
}
