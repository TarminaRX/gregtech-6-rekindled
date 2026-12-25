package gregtech.machine.storage;

import gregtech.registry.GTStorageBlocks;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A crowbar opens it. There is a single piece of any treasure inside, and nobody knows which until then. */
public final class LootCrateBlock extends Block implements ToolTarget {
    private static final long EFFORT = 500;

    public LootCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.CROWBAR || !(context.getLevel() instanceof ServerLevel level)) return 0;
        BlockPos pos = context.getClickedPos();
        if (level.removeBlock(pos, false)) {
            popResource(level, pos, DungeonLoot.rollAny(level, pos));
            popResource(level, pos, GTStorageBlocks.EMPTY_CRATE.toStack());
        }
        return EFFORT;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(ContainerBlock.toolTooltip("crowbar"));
    }
}
