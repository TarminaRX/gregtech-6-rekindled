package gregtech.machine.hopper;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.pipe.item.ItemPipeBlock;
import gregtech.pipe.item.StackLoss;
import gregtech.registry.GTHoppers;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A hopper or a queue hopper. Unlike those of vanilla, it is as solid as a whole block and can also point up. */
public final class GTHopperBlock extends MachineBlock implements ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final long SETTING_EFFORT = 200;
    /** As much light as water takes away. */
    private static final int LIGHT_BLOCKED = 3;
    /** Only its rim is wide enough to hold something. */
    private static final VoxelShape RIM = Shapes.box(0, 10 / 16.0, 0, 1, 1, 1);

    private final HopperKind kind;
    private final int slots;

    public GTHopperBlock(MachineDefinition definition, HopperKind kind) {
        super(definition, BlockBehaviour.Properties::noOcclusion);
        this.kind = kind;
        this.slots = definition.parameters().getInt("gt.invsize");
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }

    public HopperKind kind() {
        return kind;
    }

    public int slots() {
        return slots;
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    /** It points to the block that it is placed against. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    /** An item pipe below or beside it opens for it. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        Direction front = state.getValue(FACING);
        if (level.isClientSide || front == Direction.UP) return;
        BlockPos target = pos.relative(front);
        if (level.getBlockState(target).getBlock() instanceof ItemPipeBlock pipe) pipe.connect(level, target, front.getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind == HopperKind.QUEUE ? new QueueHopperBlockEntity(pos, state) : new PlainHopperBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, hopper) -> ((HopperBlockEntity) hopper).tick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HopperBlockEntity hopper) player.openMenu(hopper, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HopperBlockEntity hopper)) return 0;
        HopperSetting changed = kind.change(hopper.setting(), tool, context.isSecondaryUseActive());
        if (changed == null && tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        if (changed != null) hopper.set(changed);
        ToolTarget.tell(context, "hopper." + message(hopper.setting()), hopper.setting().amount());
        if (changed == null) return LOOKING;
        return tool == ToolTypes.SCREWDRIVER ? SETTING_EFFORT : Hammerable.NORMAL_EFFORT;
    }

    private String message(HopperSetting setting) {
        if (kind == HopperKind.QUEUE) return "largest_stack";
        if (setting.amount() <= 0) return setting.exact() ? "one_stack" : "any_amount";
        return setting.exact() ? "exact_amount" : "divisible_amount";
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighbour, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, neighbour, movedByPiston);
        if (level.getBlockEntity(pos) instanceof HopperBlockEntity hopper) hopper.onNeighbourBlockChanged();
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HopperBlockEntity hopper) StackLoss.explode(hopper.inventory(), level.random);
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof HopperBlockEntity hopper) {
            StackLoss.drop(hopper.inventory(), level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return RIM;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return LIGHT_BLOCKED;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        HopperSetting setting = stack.getOrDefault(GTHoppers.SETTING, kind.standard());
        lines.add(line("slots", ChatFormatting.AQUA, slots));
        if (kind == HopperKind.QUEUE) lines.add(line("slot_size", ChatFormatting.AQUA, setting.amount()));
        else if (setting.amount() > 0) lines.add(line("stack_size", ChatFormatting.AQUA, setting.amount()));
        if (setting.exact()) lines.add(line("exact", ChatFormatting.AQUA));
        lines.add(line("screwdriver", ChatFormatting.DARK_GRAY));
        if (kind == HopperKind.HOPPER) lines.add(line("monkey_wrench", ChatFormatting.DARK_GRAY));
        lines.add(line("magnifying_glass", ChatFormatting.DARK_GRAY));
        lines.add(line("soft_hammer", ChatFormatting.DARK_GRAY));
        lines.add(line("wrench", ChatFormatting.DARK_GRAY));
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("tooltip.gregtech.hopper." + key, values).withStyle(color);
    }
}
