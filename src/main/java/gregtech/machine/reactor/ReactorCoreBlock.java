package gregtech.machine.reactor;

import gregtech.machine.MachineBlock;
import gregtech.machine.MachineDefinition;
import gregtech.registry.GTReactors;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The core of a nuclear reactor, for one rod or four. Hot coolant leaves through its front, and what is too much of the cold one through a second side. */
public final class ReactorCoreBlock extends MachineBlock implements ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** The same side as the front means that no cold coolant leaves. */
    public static final DirectionProperty SECOND_FACING = DirectionProperty.create("second_facing");

    /** Smaller than the block, so that whoever leans against it feels it. */
    private static final VoxelShape COLLISION_SHAPE = box(1, 1, 1, 15, 15, 15);

    private final int slots;

    /** @param slots 1 or 4 */
    public ReactorCoreBlock(MachineDefinition definition, int slots) {
        super(definition, Properties::noOcclusion);
        this.slots = slots;
        registerDefaultState(defaultBlockState().setValue(SECOND_FACING, Direction.SOUTH));
    }

    public int slots() {
        return slots;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECOND_FACING);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = facingTowardsPlayer(context);
        return defaultBlockState().setValue(FACING, front).setValue(SECOND_FACING, front.getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return super.rotate(state, rotation).setValue(SECOND_FACING, rotation.rotate(state.getValue(SECOND_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(SECOND_FACING, mirror.mirror(state.getValue(SECOND_FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return slots == 1 ? new ReactorCoreBlockEntity(GTReactors.SMALL_CORE_ENTITY.get(), pos, state) : new LargeReactorCoreBlockEntity(pos, state);
    }

    /** Rods work later, together with those of all other cores. See {@link ReactorTicker}. */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return type == GTReactors.SMALL_CORE_ENTITY.get() || type == GTReactors.LARGE_CORE_ENTITY.get()
                ? (tickLevel, pos, tickState, core) -> ((ReactorCoreBlockEntity) core).moveFluids() : null;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    /** Torches and the like still see a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ReactorCoreBlockEntity core) core.touch(entity);
    }

    /** The slot below a place on the top. */
    private int slotAt(BlockPos pos, Vec3 location) {
        if (slots == 1) return 0;
        Vec3 hit = location.subtract(Vec3.atLowerCornerOf(pos));
        return (hit.x < 0.5 ? 0 : 2) + (hit.z < 0.5 ? 0 : 1);
    }

    /** As in the original it takes every click, also if nothing happens. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() == Direction.UP && !level.isClientSide && level.getBlockEntity(pos) instanceof ReactorCoreBlockEntity core) {
            core.putIn(slotAt(pos, hit.getLocation()), held, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof ReactorCoreBlockEntity core)) return 0;
        if (tool == ToolTypes.MONKEY_WRENCH) {
            Direction side = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
            level.setBlock(pos, level.getBlockState(pos).setValue(SECOND_FACING, side), Block.UPDATE_ALL);
            level.invalidateCapabilities(pos);
            return Hammerable.NORMAL_EFFORT;
        }
        if (tool == ToolTypes.PINCERS) {
            return context.getClickedFace() == Direction.UP && core.takeOut(slotAt(pos, context.getClickLocation()), context.getPlayer()) ? Hammerable.NORMAL_EFFORT : 0;
        }
        return core.useTool(tool, context);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ReactorCoreBlockEntity core) core.dropRods();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (String key : new String[] {"slots", "access", "front", "second"}) lines.add(line(key, ChatFormatting.AQUA));
        lines.add(line("coolants", ChatFormatting.GREEN));
        lines.add(line("fittings", ChatFormatting.GOLD));
        lines.add(line("contact", ChatFormatting.DARK_RED));
        for (String key : new String[] {"pincers", "soft_hammer", "geiger_counter", "thermometer", "magnifying_glass", "wrench", "monkey_wrench"}) {
            lines.add(line(key, ChatFormatting.DARK_GRAY));
        }
    }

    private static Component line(String key, ChatFormatting color) {
        return Component.translatable("tooltip.gregtech.reactor." + key).withStyle(color);
    }
}
