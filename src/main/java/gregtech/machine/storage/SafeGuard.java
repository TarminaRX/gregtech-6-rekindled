package gregtech.machine.storage;

import gregtech.registry.GTCovers;
import gregtech.tool.MaterialToolItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

/** Tools and covers go before blocks. This goes before them, so that strangers cannot turn a safe or change its covers. */
@EventBusSubscriber(modid = "gregtech")
final class SafeGuard {
    private SafeGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onClick(RightClickBlock event) {
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SafeBlock) || !changesBlocks(event.getItemStack())) return;
        if (SafeBlock.mayUse(event.getLevel(), event.getPos(), event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    private static boolean changesBlocks(ItemStack stack) {
        return stack.getItem() instanceof MaterialToolItem || GTCovers.find(stack) != null;
    }
}
