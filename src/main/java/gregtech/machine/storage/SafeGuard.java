package gregtech.machine.storage;

import gregtech.cover.CoverSide;
import gregtech.cover.Covers;
import gregtech.registry.GTCovers;
import gregtech.tool.MaterialToolItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

/** Tools and covers go before blocks. This goes before them, so that strangers cannot turn a safe or use its covers. */
@EventBusSubscriber(modid = "gregtech")
final class SafeGuard {
    private SafeGuard() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onClick(RightClickBlock event) {
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof SafeBlockEntity safe)) return;
        ItemStack held = event.getItemStack();
        CoverSide cover = event.getFace() == null ? null : Covers.at(safe, event.getFace());
        if (held.getItem() instanceof KeyItem) {
            // A key does not care what hangs above the lock.
            if (cover != null) finish(event, held.onItemUseFirst(new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec())));
            return;
        }
        if ((cover != null || changesBlocks(held)) && !safe.mayUse(event.getEntity())) finish(event, InteractionResult.FAIL);
    }

    private static void finish(RightClickBlock event, InteractionResult result) {
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    private static boolean changesBlocks(ItemStack stack) {
        return stack.getItem() instanceof MaterialToolItem || GTCovers.find(stack) != null;
    }
}
