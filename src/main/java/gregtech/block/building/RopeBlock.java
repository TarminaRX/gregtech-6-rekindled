package gregtech.block.building;

import gregtech.machine.MachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rope to climb. It hangs on a wall or a ceiling, or on another rope above it. A click with more of the same rope makes
 * it longer at its lower end, and whoever takes down the highest piece gets all of it.
 */
public final class RopeBlock extends Block {
    /** Where it is tied to. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    /** The original looks after itself in the tick after the one in which it hears of a change. */
    private static final int REACTION_TIME = 1;
    /** What each side of a block that burns best has. */
    private static final int FIRE_SPREAD_SPEED = 100;

    private static final VoxelShape[] OUTLINES = {
            Block.box(2, 0, 2, 14, 8, 14), Block.box(6, 0, 6, 10, 16, 10),
            Block.box(6, 0, 0, 10, 16, 4), Block.box(6, 0, 12, 10, 16, 16),
            Block.box(0, 0, 6, 4, 16, 10), Block.box(12, 0, 6, 16, 16, 10)};
    private static final VoxelShape[] COLLISIONS = {
            Block.box(2, 0, 2, 14, 8, 14), Block.box(7, 0, 7, 9, 16, 9),
            Block.box(7, 0, 2, 9, 16, 4), Block.box(7, 0, 12, 9, 16, 14),
            Block.box(2, 0, 7, 4, 16, 9), Block.box(12, 0, 7, 14, 16, 9)};

    private final MachineDefinition definition;
    private final int flammability;

    public RopeBlock(MachineDefinition definition) {
        super(Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.NORMAL)
                .strength(definition.parameters().getFloat("gt.hardness"), definition.parameters().getFloat("gt.resistance")));
        this.definition = definition;
        flammability = definition.parameters().getInt("gt.flammability");
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** As RGB. */
    public int color() {
        return definition.parameters().getInt("gt.color");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    // Hanging

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide) level.scheduleTick(pos, this, REACTION_TIME);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, fromPos, movedByPiston);
        if (!level.isClientSide) level.scheduleTick(pos, this, REACTION_TIME);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (holds(level, pos.relative(state.getValue(FACING))) || holds(level, pos.above())
                || level.getBlockState(pos.above()).getBlock() instanceof RopeBlock) return;
        dropResources(state, level, pos);
        level.removeBlock(pos, false);
    }

    private static boolean holds(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return true;
        BlockState state = level.getBlockState(pos);
        return state.isSolidRender(level, pos) && !(state.getBlock() instanceof LeavesBlock);
    }

    /** Makes it longer. A click with the same rope never does anything else. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!held.is(asItem())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        BlockPos.MutableBlockPos end = pos.mutable();
        do end.move(Direction.DOWN); while (level.getBlockState(end) == state);
        if (!level.isOutsideBuildHeight(end) && level.isEmptyBlock(end) && level.setBlock(end, state, UPDATE_ALL)) {
            held.consume(1, player);
            level.playSound(null, pos, SoundType.WOOL.getBreakSound(), SoundSource.BLOCKS);
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !(level.getBlockState(pos.above()).getBlock() instanceof RopeBlock)) {
            BlockPos.MutableBlockPos next = pos.mutable();
            while (level.getBlockState(next.move(Direction.DOWN)) == state) {
                popResource(level, player.blockPosition(), new ItemStack(this));
                level.removeBlock(next, false);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }

    // Shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(FACING).get3DDataValue()];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISIONS[state.getValue(FACING).get3DDataValue()];
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return flammability > 0 ? FIRE_SPREAD_SPEED : 0;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
