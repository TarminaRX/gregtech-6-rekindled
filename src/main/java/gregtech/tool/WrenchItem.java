package gregtech.tool;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Turns machines and picks them up. */
public final class WrenchItem extends MaterialToolItem {
    /** How far the outer areas of a side reach in. */
    private static final double BORDER = 0.25;

    public WrenchItem() {
        super(ToolTypes.WRENCH);
    }

    /** Goes before the block's own reaction, so that turning a machine does not open its screen. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack tool, UseOnContext context) {
        return isForTurning(context) ? turn(this, tool, context) : super.onItemUseFirst(tool, context);
    }

    /** Whether the server has to try {@link #turn}. */
    public static boolean isForTurning(UseOnContext context) {
        return !context.getLevel().isClientSide && context.getPlayer() != null
                && context.getLevel().getBlockState(context.getClickedPos()).getBlock() instanceof Turnable;
    }

    /** Turns a block to the side that was clicked, if it can face there. */
    public static InteractionResult turn(MaterialToolItem item, ItemStack tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Turnable block = (Turnable) state.getBlock();
        Direction target = targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (!block.facingProperty().getPossibleValues().contains(target) || !mayFace(block, state, target)) return InteractionResult.PASS;

        level.setBlock(pos, state.setValue(block.facingProperty(), target), Block.UPDATE_ALL);
        // Pipes and hoppers may use other sides now.
        level.invalidateCapabilities(pos);
        ToolWear.addAndBreak(tool, item.properties().wear().perUse(), context.getPlayer());
        item.playUseSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    /** The side it has already is always possible. As in the original, that costs durability as well. */
    private static boolean mayFace(Turnable block, BlockState state, Direction target) {
        return block.canTurn(state) || state.getValue(block.facingProperty()) == target;
    }

    /**
     * Every side of a block has nine areas. The middle means that side, the edges mean the side next to them, and the
     * corners mean the opposite side.
     *
     * @param hit where the block was clicked, from 0 to 1 in each direction
     */
    public static Direction targetSide(Direction face, Vec3 hit) {
        Axis across = face.getAxis() == Axis.X ? Axis.Z : Axis.X;
        Axis along = face.getAxis() == Axis.Y ? Axis.Z : Axis.Y;
        int acrossEdge = edge(hit.get(across));
        int alongEdge = edge(hit.get(along));
        if (acrossEdge != 0 && alongEdge != 0) return face.getOpposite();
        if (acrossEdge != 0) return direction(across, acrossEdge);
        if (alongEdge != 0) return direction(along, alongEdge);
        return face;
    }

    /** -1 or 1 near the lower or upper end, otherwise 0. */
    private static int edge(double position) {
        if (position < BORDER) return -1;
        return position > 1 - BORDER ? 1 : 0;
    }

    private static Direction direction(Axis axis, int sign) {
        return Direction.fromAxisAndDirection(axis, sign < 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
    }
}
