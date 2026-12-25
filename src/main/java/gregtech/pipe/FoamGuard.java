package gregtech.pipe;

import gregtech.GregTech;
import gregtech.cover.Covers;
import gregtech.registry.GTCovers;
import gregtech.tool.MaterialToolItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;

/** Keeps strangers from using tools and covers on what is in dry foam of somebody else. They can still place blocks against it. */
@EventBusSubscriber(modid = GregTech.MOD_ID)
final class FoamGuard {
    private FoamGuard() {}

    /** Before covers react. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onClick(RightClickBlock event) {
        Level level = event.getLevel();
        if (ConnectorFoam.mayUse(level, event.getPos(), event.getEntity())) return;
        event.setUseBlock(TriState.FALSE);
        ItemStack held = event.getItemStack();
        boolean hasCovers = Covers.of(level.getBlockEntity(event.getPos())) != null;
        if (held.getItem() instanceof MaterialToolItem || GTCovers.find(held) != null || hasCovers && !(held.getItem() instanceof BlockItem)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }
}
