package gregtech.tool;

import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.List;

/** Cuts leaves, bookshelves and ice in one piece. */
public final class SawItem extends MaterialToolItem {
    public SawItem() {
        super(ToolTypes.SAW);
    }

    @Override
    protected int convertDrops(BlockDropsEvent event, ItemStack tool, List<ItemStack> drops) {
        BlockState state = event.getState();
        boolean ice = state.is(BlockTags.ICE) && drops.isEmpty();
        if (!ice && !state.is(BlockTags.LEAVES) && !state.is(Blocks.BOOKSHELF)) return 0;
        drops.clear();
        drops.add(new ItemStack(state.getBlock()));
        if (state.is(Blocks.ICE)) removeMeltwater(event.getLevel(), event.getPos());
        return 0;
    }

    /** Ice turns into water right after it dropped its items, so this has to wait for a moment. */
    private static void removeMeltwater(ServerLevel level, BlockPos pos) {
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            if (level.getBlockState(pos).is(Blocks.WATER)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }));
    }
}
