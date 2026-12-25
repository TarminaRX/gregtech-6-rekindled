package gregtech.machine.rotation;

import gregtech.pipe.ConnectorItem;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** Connects an axle to what it is placed against. */
public final class AxleItem extends BlockItem {
    private final AxleBlock axle;

    public AxleItem(AxleBlock axle) {
        super(axle, new Properties().stacksTo(axle.type().definition().stackSize()));
        this.axle = axle;
    }

    /** All but the huge ones can be placed where somebody stands. */
    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        return axle.type().size() != AxleSize.HUGE || super.canPlace(context, state);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Direction placedAgainst = ConnectorItem.placedAgainst(context);
        if (!super.placeBlock(context, state)) return false;
        if (!context.getLevel().isClientSide) axle.connectAfterPlacing(context.getLevel(), context.getClickedPos(), placedAgainst, context.getPlayer());
        return true;
    }
}
