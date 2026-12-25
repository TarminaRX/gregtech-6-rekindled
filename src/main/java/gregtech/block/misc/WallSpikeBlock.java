package gregtech.block.misc;

import gregtech.material.Material;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Spikes on one side of the block, which is its facing. */
public final class WallSpikeBlock extends Block implements Turnable, OfMaterial {
    public static final DirectionProperty BASE = BlockStateProperties.FACING;
    /** How far one can sink into them. */
    private static final double SOLID = 9.6;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.DOWN, box(0, 0, 0, 16, SOLID, 16), Direction.UP, box(0, 16 - SOLID, 0, 16, 16, 16),
            Direction.NORTH, box(0, 0, 0, 16, 16, SOLID), Direction.SOUTH, box(0, 0, 16 - SOLID, 16, 16, 16),
            Direction.WEST, box(0, 0, 0, SOLID, 16, 16), Direction.EAST, box(16 - SOLID, 0, 0, 16, 16, 16)));

    private final SpikeType type;

    public WallSpikeBlock(SpikeType type) {
        super(Spikes.properties());
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(BASE, Direction.DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BASE);
    }

    @Override
    public Material material() {
        return type.material();
    }

    @Override
    public DirectionProperty facingProperty() {
        return BASE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BASE, context.getClickedFace().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Spikes.letsThrough(context) ? Shapes.empty() : SHAPES.get(state.getValue(BASE));
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPES.get(state.getValue(BASE));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        type.hurt(entity, 1);
    }

    /** The back of spikes that hang from above is smooth. */
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(BASE) != Direction.UP) Spikes.slowDown(entity);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return type.canBeDestroyedBy(entity);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BASE, rotation.rotate(state.getValue(BASE)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BASE)));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Spikes.addTooltip(type, false, lines);
    }
}
