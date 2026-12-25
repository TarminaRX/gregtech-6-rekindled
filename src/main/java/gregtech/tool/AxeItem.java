package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Fells whole trees, see {@link Felling}. */
public final class AxeItem extends MaterialToolItem {
    public AxeItem(ToolProperties properties) {
        super(properties);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        return Felling.fell(event, tool, properties());
    }
}
