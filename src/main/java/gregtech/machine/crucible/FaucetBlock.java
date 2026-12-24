package gregtech.machine.crucible;

import gregtech.block.Attachment;
import gregtech.machine.MachineDefinition;
import gregtech.material.Material;
import gregtech.material.MaterialTags;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.Turnable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * Hangs on a crucible and lets metal fall into whatever stands below, however deep that is. A click opens it for a
 * moment, and so does a redstone signal. A monkey wrench makes it open by itself every second.
 */
public final class FaucetBlock extends FoundryBlock implements Turnable {
    /** The side of the crucible. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty AUTOMATIC = BooleanProperty.create("automatic");

    private static final Map<Direction, VoxelShape> SHAPES = Attachment.shapes(5, 1, 0, 11, 6, 4);
    private static final int TICKS_BETWEEN_POURING = 20;

    /** Like a mold, it can be picked up without a tool. */
    public FaucetBlock(MachineDefinition definition) {
        super(definition, BlockBehaviour.Properties.of().noCollission());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(AUTOMATIC, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AUTOMATIC);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, Attachment.facingFor(context, false));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    private void open(BlockState state, Level level, BlockPos pos) {
        MetalSource.pourFrom(level, pos, state.getValue(FACING),
                (material, available, temperature) -> letFall(level, pos, material, available, temperature));
    }

    /** Metal that is too hot still gets through once, but that is the end of the faucet. */
    private long letFall(Level level, BlockPos pos, Material material, long available, long temperature) {
        if (!isAcidProof() && material.hasTag(MaterialTags.ACID)) return 0;
        BlockPos below = placeBelow(level, pos);
        if (temperature > maximumTemperature()) {
            CrucibleBlockEntity.fizz(level, pos);
            CrucibleBlockEntity.turnIntoLava(level, pos);
        }
        return level.getBlockState(below).getBlock() instanceof MetalReceiver receiver
                ? receiver.catchMetal(level, below, material, available, temperature) : 0;
    }

    /** The first block below that is in the way. Other faucets are not. */
    private static BlockPos placeBelow(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos below = pos.mutable().move(Direction.DOWN);
        while (below.getY() > level.getMinBuildHeight() && fallsThrough(level, below)) below.move(Direction.DOWN);
        return below.immutable();
    }

    private static boolean fallsThrough(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof MetalReceiver) && state.getCollisionShape(level, pos).isEmpty();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) open(state, level, pos);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos, boolean movedByPiston) {
        // Several changes in the same tick only open it once.
        if (!level.isClientSide && !state.getValue(AUTOMATIC) && level.hasNeighborSignal(pos)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && state.getValue(AUTOMATIC)) level.scheduleTick(pos, this, TICKS_BETWEEN_POURING);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AUTOMATIC)) {
            open(state, level, pos);
            level.scheduleTick(pos, this, TICKS_BETWEEN_POURING);
        } else if (level.hasNeighborSignal(pos)) {
            open(state, level, pos);
        }
    }

    /** Wrenches turn it by themselves. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MONKEY_WRENCH && tool != ToolTypes.SOFT_HAMMER) return 0;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        boolean automatic = tool == ToolTypes.MONKEY_WRENCH && !state.getValue(AUTOMATIC);
        level.setBlockAndUpdate(pos, state.setValue(AUTOMATIC, automatic));
        ToolTarget.tell(context, automatic ? "faucet.automatic" : "faucet.redstone");
        return Hammerable.NORMAL_EFFORT;
    }
}
