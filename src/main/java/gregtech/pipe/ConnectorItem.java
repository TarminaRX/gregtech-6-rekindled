package gregtech.pipe;

import gregtech.item.MaterialBlockItem;
import gregtech.material.Material;
import gregtech.material.MaterialForm;
import gregtech.registry.GTBuildingBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

/** Connects a pipe to what it is placed against. */
public class ConnectorItem extends MaterialBlockItem {
    private final ConnectorBlock connector;

    public ConnectorItem(ConnectorBlock block, MaterialForm form, Material material, int stackSize) {
        super(block, form, material, stackSize);
        this.connector = block;
    }

    /** Pipes that leave some room can be placed where somebody stands, unless there is foam around them. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        if (context.getItemInHand().has(GTBuildingBlocks.FOAM_ON_ITEM)) {
            BlockPos pos = context.getClickedPos();
            return context.getLevel().isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()));
        }
        return connector.diameter() < ConnectorBlock.BLOCK_WIDTH || super.canPlace(context, state);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction placedAgainst = placedAgainst(context);
        if (!super.placeBlock(context, state)) return false;
        if (!level.isClientSide) connector.connectAfterPlacing(level, pos, placedAgainst, context.getPlayer());
        return true;
    }

    /** The side of the new block that touches what was clicked. Has to be called before the block is there. */
    public static Direction placedAgainst(BlockPlaceContext context) {
        // Thin snow is like a click on the ground below, wherever it is hit.
        boolean isOnSnow = context.replacingClickedOnBlock() && isThinSnow(context.getLevel().getBlockState(context.getClickedPos()));
        return isOnSnow ? Direction.DOWN : context.getClickedFace().getOpposite();
    }

    private static boolean isThinSnow(BlockState state) {
        return state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1;
    }
}
