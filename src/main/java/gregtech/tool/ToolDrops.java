package gregtech.tool;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;

/** Lets tools change what a mined block drops, and finishes the wear that mining the block started. */
public final class ToolDrops {
    private ToolDrops() {}

    public static void convert(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player)) return;
        // The event only has a copy of the tool from before the block broke.
        ItemStack tool = player.getMainHandItem();
        if (!(tool.getItem() instanceof MaterialToolItem item)) return;
        if (!item.isCorrectToolForDrops(tool, event.getState())) {
            ToolWear.addAndBreak(tool, 0, player);
            return;
        }

        List<ItemStack> drops = new ArrayList<>(event.getDrops().stream().map(ItemEntity::getItem).toList());
        int conversions = item.convertDrops(event.getLevel(), event.getState(), drops);
        if (conversions > 0) replaceDrops(event, drops);
        ToolWear.addAndBreak(tool, conversions * item.properties().wearPerConversion(), player);
    }

    private static void replaceDrops(BlockDropsEvent event, List<ItemStack> drops) {
        event.getDrops().clear();
        drops.forEach(drop -> event.getDrops().add(createDrop(event.getLevel(), event.getPos().getCenter(), drop)));
    }

    private static ItemEntity createDrop(Level level, Vec3 position, ItemStack stack) {
        ItemEntity drop = new ItemEntity(level, position.x, position.y, position.z, stack);
        drop.setDefaultPickUpDelay();
        return drop;
    }
}
