package gregtech.item.gadget;

import gregtech.block.OreBlock;
import gregtech.registry.GTGadgets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** For testing: empties the chunk that was clicked, except for its lowest layer. Only commands give it, and only creative mode uses it. */
public final class ChunkEraserItem extends Item {
    private final boolean leavesOres;

    public ChunkEraserItem(boolean leavesOres) {
        super(new Properties());
        this.leavesOres = leavesOres;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack eraser, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide || context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) return InteractionResult.PASS;
        ChunkPos chunk = new ChunkPos(context.getClickedPos());
        for (BlockPos pos : BlockPos.betweenClosed(chunk.getMinBlockX(), level.getMinBuildHeight() + 1, chunk.getMinBlockZ(),
                chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ())) {
            if (level.isEmptyBlock(pos) || leavesOres && level.getBlockState(pos).getBlock() instanceof OreBlock) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack eraser, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GTGadgets.addDescription(this, lines);
    }
}
