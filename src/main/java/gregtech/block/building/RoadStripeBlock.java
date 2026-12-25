package gregtech.block.building;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.item.context.BlockPlaceContext;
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
 * The stripe in the middle of a road, which drives minecarts like a rail that always has power. It lies as it was placed
 * and does not turn towards others. In the second half of the block it is one with a reflector.
 */
public final class RoadStripeBlock extends BaseRailBlock implements Track, ToolTarget {
    public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE_STRAIGHT;
    public static final BooleanProperty REFLECTOR = BooleanProperty.create("reflector");

    static final long EFFORT = 1000;
    private static final float SPEED = 0.5F;
    private static final float RESISTANCE = 20;

    public RoadStripeBlock() {
        super(true, Track.properties(VANILLA_HARDNESS / 2, RESISTANCE));
        registerDefaultState(stateDefinition.any().setValue(SHAPE, RailShape.NORTH_SOUTH).setValue(REFLECTOR, false).setValue(WATERLOGGED, false));
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<? extends BaseRailBlock> codec() {
        throw new UnsupportedOperationException("There is only one of these");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, REFLECTOR, WATERLOGGED);
    }

    @Override
    @Deprecated
    public Property<RailShape> getShapeProperty() {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Vec3 hit = context.getClickLocation().subtract(Vec3.atLowerCornerOf(context.getClickedPos()));
        boolean runsEast = context.getHorizontalDirection().getAxis() == Direction.Axis.X;
        return super.getStateForPlacement(context).setValue(REFLECTOR, (runsEast ? hit.z : hit.x) > 0.5);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {}

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean movedByPiston) {
        if (level.isClientSide || canSurvive(state, level, pos)) return;
        dropResources(state, level, pos);
        level.removeBlock(pos, false);
    }

    @Override
    public float speed() {
        return SPEED;
    }

    @Override
    public float getRailMaxSpeed(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        return Track.maximumSpeed(SPEED, state, level, pos);
    }

    @Override
    public void onMinecartPass(BlockState state, Level level, BlockPos pos, AbstractMinecart cart) {
        BoosterTrackBlock.push(cart, state.getValue(SHAPE), level, pos);
    }

    /** Whatever cuts or scrapes. The crowbar comes by {@link Walking}, because it would turn a rail. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.CHISEL && tool != ToolTypes.SCISSORS && tool != ToolTypes.KNIFE) return 0;
        switchReflector(context.getLevel(), context.getClickedPos());
        return EFFORT;
    }

    static void switchReflector(Level level, BlockPos pos) {
        level.setBlock(pos, level.getBlockState(pos).cycle(REFLECTOR), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(speedTooltip());
    }
}
