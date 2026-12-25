package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Gets a sapling out of all leaves, see {@link LeafTrimming}. */
public final class BranchCutterItem extends MaterialToolItem {
    public BranchCutterItem() {
        super(ToolTypes.BRANCH_CUTTER);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        LeafTrimming.trim(event.getState(), event.getLevel().random, drops);
        return 0;
    }
}
