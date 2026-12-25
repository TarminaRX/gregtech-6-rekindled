package gregtech.block.building;

import gregtech.cover.Covers;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Something to climb and stand on. A tower of them has a ladder inside and a hatch on top, which one falls through by
 * sneaking. Without ground below it is a bridge, which holds as long as a row of others along it leads to a tower.
 */
public final class ScaffoldBlock extends MachineBlock implements CoverLimits {
    public static final IntegerProperty DESIGN = IntegerProperty.create("design", 0, 3);
    /** Hangs in the air between others. */
    public static final int BRIDGE = 0;
    /** The top of a tower. */
    public static final int TOP = 1;
    public static final int MIDDLE = 2;
    /** A single one on the ground, which is closed on all sides. */
    public static final int CLOSED = 3;

    private static final int LONGEST_BRIDGE = 255;
    /** The original looks at itself in the tick after the one in which it hears of a change. */
    private static final int REACTION_TIME = 2;

    private static final VoxelShape PLATE = Block.box(0, 14, 0, 16, 16, 16);
    private static final VoxelShape POLES = Shapes.or(Block.box(0, 0, 0, 1, 16, 1), Block.box(0, 0, 15, 1, 16, 16),
            Block.box(15, 0, 0, 16, 16, 1), Block.box(15, 0, 15, 16, 16, 16));
    private static final VoxelShape[] OPEN = new VoxelShape[4];
    private static final VoxelShape[] WITH_HATCH = new VoxelShape[4];

    static {
        for (Direction front : Direction.Plane.HORIZONTAL) {
            VoxelShape ladder = switch (front) {
                case NORTH -> Block.box(0, 0, 14, 16, 16, 16);
                case EAST -> Block.box(0, 0, 0, 2, 16, 16);
                case WEST -> Block.box(14, 0, 0, 16, 16, 16);
                default -> Block.box(0, 0, 0, 16, 16, 2);
            };
            OPEN[front.get2DDataValue()] = Shapes.or(POLES, ladder);
            WITH_HATCH[front.get2DDataValue()] = Shapes.or(POLES, ladder, PLATE);
        }
    }

    public ScaffoldBlock(MachineDefinition definition) {
        super(definition, properties -> properties.noOcclusion().isValidSpawn((state, level, pos, type) -> false));
        registerDefaultState(defaultBlockState().setValue(DESIGN, TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DESIGN);
    }

    /** Only there for covers. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScaffoldBlockEntity(pos, state);
    }

    // Placing

    /** The front is towards the player, or on the side that was clicked when sneaking. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = context.getHorizontalDirection().getOpposite();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            front = context.getClickedFace().getAxis().isHorizontal() ? context.getClickedFace() : Direction.SOUTH;
        }
        BlockState state = defaultBlockState().setValue(FACING, front);
        return state.setValue(DESIGN, designAt(context.getLevel(), context.getClickedPos()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) adjust(level, pos, state);
    }

    // Standing

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        // Also after a wrench turned it, because bridges hold on along their front.
        if (!level.isClientSide) level.scheduleTick(pos, this, REACTION_TIME);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, fromPos, movedByPiston);
        if (!level.isClientSide) level.scheduleTick(pos, this, REACTION_TIME);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        adjust(level, pos, state);
    }

    private void adjust(Level level, BlockPos pos, BlockState state) {
        if (!stands(level, pos) && !isHeldByBridge(level, pos, state)) {
            dropResources(state, level, pos, level.getBlockEntity(pos));
            level.removeBlock(pos, false);
            return;
        }
        BlockState wanted = state.setValue(DESIGN, designAt(level, pos));
        if (wanted != state) level.setBlock(pos, wanted, UPDATE_ALL);
        if (wanted.getValue(DESIGN) != CLOSED) dropCovers(level, pos);
    }

    /** There is no place for them any more once it is open. */
    private static void dropCovers(Level level, BlockPos pos) {
        Covers covers = Covers.of(level.getBlockEntity(pos));
        if (covers == null) return;
        for (Direction side : Direction.values()) {
            if (covers.at(side) != null) popResource(level, pos.relative(side), covers.remove(side));
        }
    }

    private static int designAt(BlockGetter level, BlockPos pos) {
        if (!stands(level, pos)) return BRIDGE;
        if (isScaffold(level, pos.above())) return MIDDLE;
        return isScaffold(level, pos.below()) ? TOP : CLOSED;
    }

    private static boolean stands(BlockGetter level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        return ground.getBlock() instanceof ScaffoldBlock || ground.isSolidRender(level, below) && !(ground.getBlock() instanceof LeavesBlock);
    }

    private static boolean isScaffold(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof ScaffoldBlock;
    }

    private static boolean isHeldByBridge(Level level, BlockPos pos, BlockState state) {
        Axis along = state.getValue(FACING).getAxis();
        for (Direction.AxisDirection direction : Direction.AxisDirection.values()) {
            BlockPos.MutableBlockPos next = pos.mutable();
            for (int i = 0; i < LONGEST_BRIDGE; i++) {
                next.move(Direction.fromAxisAndDirection(along, direction));
                // What is behind the end of the loaded world may well hold it.
                if (!level.isLoaded(next)) return true;
                if (!isScaffold(level, next)) break;
                if (stands(level, next)) return true;
            }
        }
        return false;
    }

    // Shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(DESIGN) == BRIDGE ? PLATE : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int front = state.getValue(FACING).get2DDataValue();
        return switch (state.getValue(DESIGN)) {
            case BRIDGE -> PLATE;
            case CLOSED -> Shapes.block();
            case TOP -> context == CollisionContext.empty() || !context.isDescending() && context.isAbove(Shapes.block(), pos, true)
                    ? WITH_HATCH[front] : OPEN[front];
            default -> OPEN[front];
        };
    }

    /** Things can stand on all of them, and hang only on a closed one. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(DESIGN) == CLOSED ? Shapes.block() : PLATE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return state.getValue(DESIGN) != CLOSED;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return state.getValue(DESIGN) == CLOSED;
    }

    /** Players may stand in the way of a new one, unless they sneak. */
    static boolean ignoresPlayer(@Nullable Player player) {
        return player == null || !player.isShiftKeyDown();
    }
}
