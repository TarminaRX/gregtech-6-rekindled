package gregtech.tool;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;
import java.util.Map;

/** Works stone and stone bricks into the next pattern while mining them. */
public final class ChiselItem extends MaterialToolItem {
    private static final Map<Block, Block> RESULTS = Map.of(
            Blocks.STONE, Blocks.CHISELED_STONE_BRICKS,
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE,
            Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE);

    public ChiselItem() {
        super(ToolTypes.CHISEL);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        Block result = RESULTS.get(event.getState().getBlock());
        if (result == null) return 0;
        drops.clear();
        drops.add(new ItemStack(result));
        return 0;
    }
}
