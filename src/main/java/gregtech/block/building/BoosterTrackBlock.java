package gregtech.block.building;

import com.mojang.serialization.MapCodec;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A rail that doubles the speed of a minecart while it has power, and brakes it otherwise. It passes power on over eight
 * more of the same kind. A soft hammer switches it until something changes next to it.
 */
public final class BoosterTrackBlock extends BaseRailBlock implements Track, ToolTarget {
    public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE_STRAIGHT;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private static final int FARTHEST = 8;
    private static final double MOVING = 0.01;
    private static final double STOPPING = 0.03;
    private static final double PUSH = 0.02;

    private final float speed;

    public BoosterTrackBlock(float speed, float resistance) {
        super(true, Track.properties(VANILLA_HARDNESS, resistance));
        this.speed = speed;
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(POWERED, false).setValue(WATERLOGGED, false));
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        throw new UnsupportedOperationException("Rails need a speed");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, POWERED, WATERLOGGED);
    }

    @Override
    @Deprecated
    public Property<RailShape> getShapeProperty() {
        return SHAPE;
    }

    @Override
    public float speed() {
        return speed;
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        return Track.maximumSpeed(speed, state, level, pos);
    }

    /** Does not check whether it still has something to lie on. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean movedByPiston) {
        BlockState current = level.getBlockState(pos);
        if (level.isClientSide || !current.is(this)) return;
        boolean hasPower = level.hasNeighborSignal(pos) || isPoweredAlong(level, pos, current, true, 0) || isPoweredAlong(level, pos, current, false, 0);
        if (hasPower == current.getValue(POWERED)) return;
        level.setBlock(pos, current.setValue(POWERED, hasPower), UPDATE_ALL);
        level.updateNeighborsAt(pos.below(), this);
        if (current.getValue(SHAPE).isAscending()) level.updateNeighborsAt(pos.above(), this);
    }

    private boolean isPoweredAlong(Level level, BlockPos pos, BlockState state, boolean forward, int distance) {
        if (distance >= FARTHEST) return false;
        RailShape shape = state.getValue(SHAPE);
        boolean runsNorth = shape == RailShape.NORTH_SOUTH || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
        Direction ahead = runsNorth ? forward ? Direction.SOUTH : Direction.NORTH : forward ? Direction.WEST : Direction.EAST;
        boolean goesUp = shape == switch (ahead) {
            case SOUTH -> RailShape.ASCENDING_SOUTH;
            case NORTH -> RailShape.ASCENDING_NORTH;
            case WEST -> RailShape.ASCENDING_WEST;
            default -> RailShape.ASCENDING_EAST;
        };
        BlockPos next = goesUp ? pos.relative(ahead).above() : pos.relative(ahead);
        return hasPower(level, next, runsNorth, forward, distance) || !goesUp && hasPower(level, next.below(), runsNorth, forward, distance);
    }

    private boolean hasPower(Level level, BlockPos pos, boolean runsNorth, boolean forward, int distance) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this) || !state.getValue(POWERED)) return false;
        RailShape shape = state.getValue(SHAPE);
        boolean alsoRunsNorth = shape == RailShape.NORTH_SOUTH || shape == RailShape.ASCENDING_NORTH || shape == RailShape.ASCENDING_SOUTH;
        return alsoRunsNorth == runsNorth && (level.hasNeighborSignal(pos) || isPoweredAlong(level, pos, state, forward, distance + 1));
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        Vec3 motion = cart.getDeltaMovement();
        double pace = motion.horizontalDistance();
        if (state.getValue(POWERED)) push(cart, state.getValue(SHAPE), level, pos);
        else if (pace < STOPPING) cart.setDeltaMovement(Vec3.ZERO);
        else cart.setDeltaMovement(motion.x / 2, 0, motion.z / 2);
    }

    /** Doubles its speed, or gets it going away from a wall. */
    static void push(AbstractMinecart cart, RailShape shape, Level level, BlockPos pos) {
        Vec3 motion = cart.getDeltaMovement();
        if (motion.horizontalDistance() > MOVING) {
            cart.setDeltaMovement(motion.multiply(2, 1, 2));
            return;
        }
        Direction back = switch (shape) {
            case EAST_WEST -> Direction.WEST;
            case NORTH_SOUTH -> Direction.NORTH;
            default -> null;
        };
        if (back == null) return;
        for (Direction wall : new Direction[] {back, back.getOpposite()}) {
            BlockPos behind = pos.relative(wall);
            if (!level.getBlockState(behind).isRedstoneConductor(level, behind)) continue;
            Direction away = wall.getOpposite();
            cart.setDeltaMovement(away.getAxis() == Direction.Axis.X ? away.getStepX() * PUSH : motion.x, motion.y,
                    away.getAxis() == Direction.Axis.Z ? away.getStepZ() * PUSH : motion.z);
            return;
        }
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.SOFT_HAMMER) return 0;
        BlockPos pos = context.getClickedPos();
        context.getLevel().setBlock(pos, context.getLevel().getBlockState(pos).cycle(POWERED), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        return Hammerable.NORMAL_EFFORT;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(speedTooltip());
    }
}
