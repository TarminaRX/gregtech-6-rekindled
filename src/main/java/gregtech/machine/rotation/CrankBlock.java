package gregtech.machine.rotation;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTRotation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Hangs on another block and turns it by hand. One click is enough: it goes on until the player clicks something else.
 * It also gives a redstone signal to the block it hangs on.
 */
public final class CrankBlock extends MachineBlock implements RotationPort {
    /** Points at the block it hangs on. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACTIVE = RotationConverterBlock.ACTIVE;

    private static final float CLICK_VOLUME = 0.5F;
    private static final int FULL_SIGNAL = 15;
    private static final int THICKNESS = 3;
    private static final int MARGIN = 2;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) SHAPES.put(side, shapeOn(side));
    }

    public CrankBlock(MachineDefinition definition) {
        super(definition, properties -> properties.noOcclusion().noCollission());
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    private static VoxelShape shapeOn(Direction side) {
        double[] from = {MARGIN, MARGIN, MARGIN};
        double[] to = {16 - MARGIN, 16 - MARGIN, 16 - MARGIN};
        int axis = side.getAxis().ordinal();
        boolean isUpper = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        from[axis] = isUpper ? 16 - THICKNESS : 0;
        to[axis] = isUpper ? 16 : THICKNESS;
        return box(from[0], from[1], from[2], to[0], to[1], to[2]);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    @Override
    public boolean hasShaft(BlockState state, Direction side) {
        return side == state.getValue(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, GTRotation.CRANK_ENTITY.get(), level.isClientSide
                ? (tickLevel, pos, tickState, crank) -> {
                    if (tickState.getValue(ACTIVE)) RotatingBlockEntity.rattle(tickLevel, pos, RotatingBlockEntity.PART_VOLUME);
                }
                : (tickLevel, pos, tickState, crank) -> crank.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            setActive(level, pos, state, true);
            level.playSound(null, pos, SoundEvents.MINECART_RIDING, SoundSource.BLOCKS, CLICK_VOLUME, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void setActive(Level level, BlockPos pos, BlockState state, boolean active) {
        if (state.getValue(ACTIVE) == active) return;
        level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
        updateRedstone(level, pos, state);
    }

    /** The block it hangs on can pass on the signal. */
    private static void updateRedstone(Level level, BlockPos pos, BlockState state) {
        level.updateNeighborsAt(pos.relative(state.getValue(FACING)), state.getBlock());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && state.getValue(ACTIVE)) updateRedstone(level, pos, state);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** @param side from the block that asks to this one */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(ACTIVE) && side == state.getValue(FACING).getOpposite() ? FULL_SIGNAL : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return getSignal(state, level, pos, side);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(RotationTooltips.line("crank", ChatFormatting.GOLD));
    }
}
