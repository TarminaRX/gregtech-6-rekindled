package gregtech.pipe;

import com.mojang.serialization.MapCodec;
import gregtech.cover.CoverAccess;
import gregtech.cover.CoverHosts;
import gregtech.tool.Hammerable;
import gregtech.tool.MaterialToolItem;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.WrenchItem;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * A block that connects to its neighbours, side by side: a pipe, an axle, and later a wire.
 *
 * <p>It connects to the block it is placed against, and to those that already reach for it. A tool opens and closes
 * every side by hand. A connection stays when its neighbour goes away, and then is an open end. The connections are part
 * of the block state, so they are saved, sent to clients and drawn without a block entity having to do anything.
 *
 * <p>This class knows nothing about what flows through.
 */
public abstract class ConnectorBlock extends BaseEntityBlock implements ToolTarget {
    /** In the order of the original, and without a copy of the array every time. */
    static final Direction[] SIDES = Direction.values();
    protected static final int BLOCK_WIDTH = 16;

    private static final Map<Direction, BooleanProperty> CONNECTIONS = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final int LIGHT_BLOCKED_BY_THICK = 3;
    private static final int LIGHT_BLOCKED_BY_THIN = 1;

    private final int diameter;
    private final boolean hurtsOnTouch;

    /**
     * @param diameter     in sixteenths of a block
     * @param hurtsOnTouch whether creatures have to be able to get so close that {@link #entityInside} notices them
     */
    protected ConnectorBlock(Properties properties, int diameter, boolean hurtsOnTouch) {
        // The shape depends on how wide the neighbours are, so it cannot be remembered for each state.
        super(diameter == BLOCK_WIDTH ? properties : properties.noOcclusion().dynamicShape());
        this.diameter = diameter;
        this.hurtsOnTouch = hurtsOnTouch;
        BlockState state = stateDefinition.any();
        for (Direction side : SIDES) state = state.setValue(CONNECTIONS.get(side), false);
        registerDefaultState(state);
    }

    /** Whether the same things can flow through both. */
    protected abstract boolean joins(ConnectorBlock other);

    /**
     * Whether something that is neither a connector nor air nor a liquid can be connected to.
     *
     * @param neighbour the position of that block
     * @param side      the side of that block which would be used
     */
    protected abstract boolean canConnectTo(Level level, BlockPos neighbour, Direction side);

    /** Whether it can also be connected to connectors that it does not join. Those do not connect back. */
    protected boolean connectsToStrangers() {
        return false;
    }

    /** Called before a side is opened, also if that turns out to be impossible. It can close others. */
    protected void beforeConnecting(Level level, BlockPos pos, Direction side) {}

    /** What opens and closes connections. */
    protected abstract MaterialToolItem connectingTool();

    /** In sixteenths of a block. */
    public final int diameter() {
        return diameter;
    }

    public static boolean isConnected(BlockState state, Direction side) {
        return state.getValue(CONNECTIONS.get(side));
    }

    /** The state with a side opened or closed, whatever is next to it. */
    public static BlockState withConnection(BlockState state, Direction side, boolean connected) {
        return state.setValue(CONNECTIONS.get(side), connected);
    }

    /**
     * Connects to a neighbour, or opens an end into air or a liquid. Another connector also connects back.
     *
     * @return whether they are connected now
     */
    public final boolean connect(Level level, BlockPos pos, Direction side) {
        if (isConnected(level.getBlockState(pos), side)) return true;
        beforeConnecting(level, pos, side);
        BlockPos neighbourPos = pos.relative(side);
        if (!CoverAccess.allowsConnecting(level.getBlockEntity(pos), side)) return false;
        BlockState neighbour = level.getBlockState(neighbourPos);
        if (neighbour.getBlock() instanceof ConnectorBlock connector) {
            if (!joins(connector) && !connectsToStrangers()) return false;
            if (!CoverAccess.allowsConnecting(level.getBlockEntity(neighbourPos), side.getOpposite())) return false;
            setConnection(level, pos, side, true);
            if (!joins(connector)) return true;
            connector.beforeConnecting(level, neighbourPos, side.getOpposite());
            setConnection(level, neighbourPos, side.getOpposite(), true);
            return true;
        }
        if (!neighbour.isAir() && !(neighbour.getBlock() instanceof LiquidBlock)
                && !canConnectTo(level, neighbourPos, side.getOpposite())) return false;
        setConnection(level, pos, side, true);
        return true;
    }

    /** Closes a side. If there is another connector, it closes its end as well. */
    public final void disconnect(Level level, BlockPos pos, Direction side) {
        setConnection(level, pos, side, false);
        BlockPos neighbourPos = pos.relative(side);
        if (level.getBlockState(neighbourPos).getBlock() instanceof ConnectorBlock connector && joins(connector)) {
            setConnection(level, neighbourPos, side.getOpposite(), false);
        }
    }

    /** Connects a block that was just placed. */
    public final void connectAfterPlacing(Level level, BlockPos pos, Direction placedAgainst) {
        connect(level, pos, placedAgainst);
        for (Direction side : SIDES) {
            BlockState neighbour = level.getBlockState(pos.relative(side));
            if (neighbour.getBlock() instanceof ConnectorBlock connector && joins(connector)
                    && isConnected(neighbour, side.getOpposite())) connect(level, pos, side);
        }
    }

    /** Only tells neighbours and clients if something changes. */
    private static void setConnection(Level level, BlockPos pos, Direction side, boolean connected) {
        BlockState state = level.getBlockState(pos);
        if (isConnected(state, side) == connected) return;
        level.setBlock(pos, withConnection(state, side, connected), Block.UPDATE_ALL);
    }

    /** The middle of a face means that side, its edges the sides next to it, and its corners the far side. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != connectingTool().properties()) return 0;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction side = WrenchItem.targetSide(
                context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (!isConnected(level.getBlockState(pos), side)) return connect(level, pos, side) ? Hammerable.NORMAL_EFFORT : 0;
        disconnect(level, pos, side);
        return Hammerable.NORMAL_EFFORT;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        CONNECTIONS.values().forEach(builder::add);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return moveConnections(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return moveConnections(state, mirror::mirror);
    }

    private static BlockState moveConnections(BlockState state, UnaryOperator<Direction> movement) {
        BlockState moved = state;
        for (Direction side : SIDES) moved = withConnection(moved, movement.apply(side), isConnected(state, side));
        return moved;
    }

    /**
     * What can be clicked. As in the original, a thin pipe counts as a whole block for whoever holds the tool for it or a cover,
     * because otherwise most of its sides would be out of reach.
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (diameter == BLOCK_WIDTH || isHolding(context, connectingTool().properties()) || CoverHosts.needsWholeBlock(context)) return ConnectorShapes.FULL_BLOCK;
        return ConnectorShapes.outline(diameter, state);
    }

    /** Whether somebody holds this tool, or an electric one that does the same. */
    protected static boolean isHolding(CollisionContext context, ToolProperties tool) {
        return context instanceof EntityCollisionContext user && user.getEntity() instanceof LivingEntity holder
                && holder.getMainHandItem().getItem() instanceof MaterialToolItem held && held.usedAs() == tool;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (diameter == BLOCK_WIDTH) return hurtsOnTouch ? ConnectorShapes.TOUCHABLE_BLOCK : ConnectorShapes.FULL_BLOCK;
        return ConnectorShapes.collision(diameter, hurtsOnTouch, PipeArms.find(level, pos, state));
    }

    /** Torches and the like hold on to what can be seen. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return ConnectorShapes.outline(diameter, state);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return ConnectorShapes.outline(diameter, state);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        if (diameter == BLOCK_WIDTH) return level.getMaxLightLevel();
        return diameter > BLOCK_WIDTH / 2 ? LIGHT_BLOCKED_BY_THICK : LIGHT_BLOCKED_BY_THIN;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected final MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Pipes are only created from the exported data");
    }
}
