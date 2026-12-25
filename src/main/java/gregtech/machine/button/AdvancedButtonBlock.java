package gregtech.machine.button;

import com.mojang.serialization.MapCodec;
import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.machine.storage.CoverLimits;
import gregtech.registry.GTSensors;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.Turnable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A button, switch or lamp with a picture on it. It also stays where there is no wall behind it. */
public final class AdvancedButtonBlock extends BaseEntityBlock implements ToolTarget, Turnable, CoverLimits {
    /** Away from the wall. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether its picture glows. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The index of its {@link ButtonDesign}. */
    public static final IntegerProperty DESIGN = IntegerProperty.create("design", 0, ButtonDesign.count() - 1);

    private static final String[] TOOLTIPS = {"screwdriver", "wire_cutter", "monkey_wrench", "soft_hammer", "chisel", "magnifying_glass", "sneak"};

    private final MachineDefinition definition;

    public AdvancedButtonBlock(MachineDefinition definition) {
        super(MachineBlock.propertiesOf(definition).noOcclusion().noCollission());
        this.definition = definition;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(DESIGN, 0));
    }

    public MachineDefinition definition() {
        return definition;
    }

    /** Only needed to define blocks in data files, which Minecraft does not support yet. */
    @Override
    protected MapCodec<AdvancedButtonBlock> codec() {
        throw new UnsupportedOperationException("Machines are only created from the exported data");
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, DESIGN);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        ButtonSettings settings = context.getItemInHand().getOrDefault(GTSensors.BUTTON_SETTINGS, ButtonSettings.DEFAULT);
        return defaultBlockState().setValue(FACING, context.getClickedFace()).setValue(DESIGN, settings.design()).setValue(LIT, settings.glowsUnpressed());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case DOWN -> box(4, 14, 4, 12, 16, 12);
            case UP -> box(4, 0, 4, 12, 2, 12);
            case NORTH -> box(4, 4, 14, 12, 12, 16);
            case SOUTH -> box(4, 4, 0, 12, 12, 2);
            case WEST -> box(14, 4, 4, 16, 12, 12);
            case EAST -> box(0, 4, 4, 2, 12, 12);
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AdvancedButtonBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, GTSensors.BUTTON_ENTITY.get(), (tickLevel, pos, tickState, button) -> button.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AdvancedButtonBlockEntity button) || button.settings().isLamp()) return InteractionResult.PASS;
        if (!level.isClientSide) button.press();
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Somebody uses a remote activator that is linked to it. @return whether the remote should remember it any longer */
    public boolean activateRemotely(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof AdvancedButtonBlockEntity button)) return false;
        button.pressQuietly();
        return true;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        return context.getLevel().getBlockEntity(context.getClickedPos()) instanceof AdvancedButtonBlockEntity button ? button.useTool(tool, context) : 0;
    }

    // Redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof AdvancedButtonBlockEntity button ? button.signal() : 0;
    }

    /** Strong enough to go through the wall. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return direction == state.getValue(FACING) ? getSignal(state, level, pos, direction) : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AdvancedButtonBlockEntity button) button.onNeighbourChanged();
    }

    /** What it powers through the wall has to notice that it is gone, or that it hangs on another one now. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && (!newState.is(this) || newState.getValue(FACING) != state.getValue(FACING))) {
            level.updateNeighborsAt(pos, this);
            level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), this);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // Covers

    @Override
    public boolean takesCovers() {
        return false;
    }

    @Override
    public boolean allowsCover(BlockState state, Direction side) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String key : TOOLTIPS) lines.add(Component.translatable("tooltip.gregtech.advanced_button." + key).withStyle(ChatFormatting.DARK_GRAY));
    }
}
