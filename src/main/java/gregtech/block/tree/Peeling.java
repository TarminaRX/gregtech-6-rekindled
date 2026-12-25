package gregtech.block.tree;

import gregtech.material.MaterialCatalog;
import gregtech.registry.MaterialItemLookup;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/** Taking the bark off logs with a blade. */
final class Peeling {
    private Peeling() {}

    static boolean isBlade(ToolProperties tool) {
        return tool == ToolTypes.AXE || tool == ToolTypes.SAW || tool == ToolTypes.KNIFE;
    }

    static ItemStack dust(String material) {
        return MaterialItemLookup.stack("dust", MaterialCatalog.get().material(material), 1);
    }

    static void give(UseOnContext context, ItemStack bark) {
        Player player = context.getPlayer();
        if (player == null || !player.getInventory().add(bark)) {
            Block.popResource(context.getLevel(), context.getClickedPos().relative(context.getClickedFace()), bark);
        }
    }
}
