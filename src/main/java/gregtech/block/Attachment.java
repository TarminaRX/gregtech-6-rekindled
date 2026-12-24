package gregtech.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * What small blocks that hang on the side of another one have in common, such as taps and faucets.
 *
 * <p>They face the block they hang on. As in the original they stay where they are when that block is gone.
 */
public final class Attachment {
    private static final double SIZE = 16;
    /** Where the original turns them if nothing suitable was clicked. */
    private static final Direction DEFAULT = Direction.EAST;

    private Attachment() {}

    /**
     * The side of a new block that touches the clicked one.
     *
     * @param canStand whether it can be placed on top of something
     */
    public static Direction facingFor(BlockPlaceContext context, boolean canStand) {
        Direction facing = context.getClickedFace().getOpposite();
        if (facing.getAxis().isHorizontal()) return facing;
        return canStand ? Direction.DOWN : DEFAULT;
    }

    /** The shape for every horizontal facing, from the corners of the one that hangs on a block in the north. */
    public static Map<Direction, VoxelShape> shapes(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.NORTH, Block.box(fromX, fromY, fromZ, toX, toY, toZ));
        shapes.put(Direction.EAST, Block.box(SIZE - toZ, fromY, fromX, SIZE - fromZ, toY, toX));
        shapes.put(Direction.SOUTH, Block.box(SIZE - toX, fromY, SIZE - toZ, SIZE - fromX, toY, SIZE - fromZ));
        shapes.put(Direction.WEST, Block.box(fromZ, fromY, SIZE - toX, toZ, toY, SIZE - fromX));
        return shapes;
    }
}
