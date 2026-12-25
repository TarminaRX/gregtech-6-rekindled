package gregtech.block.building;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Trodden earth. It is only half as high next to a path that is one block lower, so that nobody has to jump. */
public final class PathBlock extends Block {
    public static final BooleanProperty HALF = BooleanProperty.create("half");

    /** Twice as hard as grass, and half as much again against explosions. */
    private static final float HARDNESS = 1.2F;
    private static final float RESISTANCE = 0.9F;
    private static final double FASTER = 1.1;
    private static final double FASTER_ABOVE_ICE = 1.05;
    private static final int LIGHT_BLOCKED = 3;
    private static final VoxelShape HALF_SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    /** Closed on all sides but the top, where it is a little lower than a block even if nobody sinks in. */
    private static final VoxelShape SUPPORT = Shapes.or(Block.box(0, 0, 0, 16, 15, 16), Block.box(0, 15, 0, 16, 16, 1),
            Block.box(0, 15, 15, 16, 16, 16), Block.box(0, 15, 0, 1, 16, 16), Block.box(15, 15, 0, 16, 16, 16));

    public PathBlock() {
        super(Properties.of().mapColor(MapColor.DIRT).strength(HARDNESS, RESISTANCE).sound(SoundType.GRASS).noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false));
        registerDefaultState(defaultBlockState().setValue(HALF, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    /** The state that it has to have at a place. */
    public BlockState stateAt(BlockGetter level, BlockPos pos) {
        boolean leadsDown = Direction.Plane.HORIZONTAL.stream().anyMatch(side -> level.getBlockState(pos.relative(side).below()).is(this));
        return defaultBlockState().setValue(HALF, leadsDown);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return stateAt(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) return;
        adjust(level, pos);
        adjustHigherOnes(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide && !newState.is(this)) adjustHigherOnes(level, pos);
    }

    /** Blocks hear nothing of what changes diagonally below them. */
    private void adjustHigherOnes(Level level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) adjust(level, pos.relative(side).above());
    }

    private void adjust(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) return;
        BlockState wanted = stateAt(level, pos);
        if (state != wanted) level.setBlock(pos, wanted, UPDATE_ALL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) ? HALF_SHAPE : Shapes.block();
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SUPPORT;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        boolean isIcy = state.getValue(HALF) && ColoredBlock.isSlippery(level, pos.below());
        ColoredBlock.speedUp(entity, isIcy ? FASTER_ABOVE_ICE : FASTER);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(ColoredBlock.SPEED_TOOLTIP).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(ColoredBlock.SPAWN_TOOLTIP).withStyle(ChatFormatting.AQUA));
    }
}
