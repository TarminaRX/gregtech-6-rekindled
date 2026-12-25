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

        boolean collects = item.collectsDrops(tool);
        boolean smelts = Autosmelting.smelts(event.getLevel(), tool);
        List<ItemStack> before = event.getDrops().stream().map(ItemEntity::getItem).toList();
        List<ItemStack> drops = new ArrayList<>(before);
        int conversions = item.convertDrops(event, tool, drops);
        // Harvesting the blocks around may already have been too much for it.
        boolean isBroken = tool.isEmpty();
        if (smelts) Autosmelting.smelt(event.getLevel(), drops);
        if (!drops.equals(before)) replaceDrops(event, drops);
        if (collects) collect(event.getDrops(), player);
        if (!isBroken) ToolWear.addAndBreak(tool, conversions * item.properties().wear().perConversion(), player);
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

    /** Picks up everything there is room for, in a way that other mods notice. The rest drops as usual. */
    private static void collect(List<ItemEntity> drops, Player player) {
        drops.forEach(drop -> {
            drop.setNoPickUpDelay();
            drop.playerTouch(player);
            drop.setDefaultPickUpDelay();
        });
        drops.removeIf(ItemEntity::isRemoved);
    }
}
