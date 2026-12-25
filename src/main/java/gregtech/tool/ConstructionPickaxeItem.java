package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Takes ender chests down in one piece, like everything else that somebody has built. */
public final class ConstructionPickaxeItem extends MaterialToolItem {
    public ConstructionPickaxeItem() {
        super(ToolTypes.CONSTRUCTION_PICKAXE);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (event.getState().is(Blocks.ENDER_CHEST)) {
            drops.clear();
            drops.add(new ItemStack(Blocks.ENDER_CHEST));
        }
        return 0;
    }
}
