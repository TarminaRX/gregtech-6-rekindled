package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Swords and knives, which cut vines off in one piece, and get more out of grass. */
public final class BladeItem extends MaterialToolItem {
    public BladeItem(ToolProperties properties) {
        super(properties);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        if (event.getState().is(Blocks.VINE)) {
            drops.clear();
            drops.add(new ItemStack(Blocks.VINE));
        } else {
            PlantCutting.cut(event.getState(), event.getLevel().random, ToolEnchantments.fortune(event.getLevel(), tool), drops);
        }
        return 0;
    }
}
