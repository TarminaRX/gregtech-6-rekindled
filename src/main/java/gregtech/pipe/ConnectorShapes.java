package gregtech.pipe;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The shapes of pipes and the like. There are not many different ones, so all of them share these. */
final class ConnectorShapes {
    static final VoxelShape FULL_BLOCK = Shapes.block();
    private static final int BLOCK = 16;
    /** How far creatures can reach into something hot, in sixteenths of a block. */
    private static final int TOUCHING_DEPTH = 2;
    /** A block that is a little smaller than it looks, so that whoever stands on it touches it. */
    static final VoxelShape TOUCHABLE_BLOCK = box(TOUCHING_DEPTH, TOUCHING_DEPTH, TOUCHING_DEPTH,
            BLOCK - TOUCHING_DEPTH, BLOCK - TOUCHING_DEPTH, BLOCK - TOUCHING_DEPTH);

    private record Collision(int diameter, boolean touchable, int arms) {}

    /** One for every diameter and every combination of connections. */
    private static final VoxelShape[][] OUTLINES = new VoxelShape[BLOCK + 1][1 << ConnectorBlock.SIDES.length];
    private static final Map<Collision, VoxelShape> COLLISIONS = new ConcurrentHashMap<>();

    private ConnectorShapes() {}

    /** A single box around everything that can be seen, as in the original. */
    static VoxelShape outline(int diameter, BlockState state) {
        if (diameter == BLOCK) return FULL_BLOCK;
        int connections = 0;
        for (Direction side : ConnectorBlock.SIDES) {
            if (ConnectorBlock.isConnected(state, side)) connections |= 1 << side.ordinal();
        }
        VoxelShape outline = OUTLINES[diameter][connections];
        if (outline == null) OUTLINES[diameter][connections] = outline = createOutline(diameter, connections);
        return outline;
    }

    private static VoxelShape createOutline(int diameter, int connections) {
        double low = (BLOCK - diameter) / 2.0;
        double high = BLOCK - low;
        return box(has(connections, Direction.WEST) ? 0 : low, has(connections, Direction.DOWN) ? 0 : low,
                has(connections, Direction.NORTH) ? 0 : low, has(connections, Direction.EAST) ? BLOCK : high,
                has(connections, Direction.UP) ? BLOCK : high, has(connections, Direction.SOUTH) ? BLOCK : high);
    }

    private static boolean has(int connections, Direction side) {
        return (connections & 1 << side.ordinal()) != 0;
    }

    /**
     * What stops creatures: the middle and each arm.
     *
     * @param touchable whether the arms are shorter than they look, see {@link #TOUCHABLE_BLOCK}
     */
    static VoxelShape collision(int diameter, boolean touchable, int arms) {
        return COLLISIONS.computeIfAbsent(new Collision(diameter, touchable, arms), ConnectorShapes::createCollision);
    }

    private static VoxelShape createCollision(Collision collision) {
        VoxelShape shape = Shapes.empty();
        int margin = collision.touchable ? TOUCHING_DEPTH : 0;
        for (PipeGeometry.Box part : PipeGeometry.boxes(collision.diameter, collision.arms)) {
            shape = Shapes.or(shape, box(Math.max(margin, part.fromX()), Math.max(margin, part.fromY()),
                    Math.max(margin, part.fromZ()), Math.min(BLOCK - margin, part.toX()),
                    Math.min(BLOCK - margin, part.toY()), Math.min(BLOCK - margin, part.toZ())));
        }
        return shape;
    }

    private static VoxelShape box(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        return Block.box(fromX, fromY, fromZ, toX, toY, toZ);
    }
}
