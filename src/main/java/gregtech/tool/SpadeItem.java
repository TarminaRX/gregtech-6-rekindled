package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Digs up grass, clay and the like in one piece. Blocks take it for a shovel. */
public final class SpadeItem extends MaterialToolItem {
    public SpadeItem() {
        super(ToolTypes.SPADE);
    }

    @Override
    public ToolProperties usedAs() {
        return ToolTypes.SHOVEL;
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (!event.getState().is(ToolTypes.DUG_WHOLE)) return 0;
        drops.clear();
        drops.add(new ItemStack(event.getState().getBlock()));
        return 0;
    }
}
