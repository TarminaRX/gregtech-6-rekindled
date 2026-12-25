package gregtech.machine.extender;

import gregtech.machine.MachineDefinition;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import gregtech.tool.Turnable;
import gregtech.tool.WrenchItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Stands for the block at its front, on all other sides. Its front in turn leads to a second side. Filters are extenders as well. */
public final class ExtenderBlock extends RelayBlock implements Turnable, ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Where something that comes in through the front goes to. It can be the front itself. */
    public static final DirectionProperty SECOND_FACING = DirectionProperty.create("second_facing");

    /** Looking further down or up than this places it upright. */
    private static final float STEEP = 65;

    public ExtenderBlock(MachineDefinition definition, Kind kind) {
        super(definition, kind);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(SECOND_FACING, Direction.DOWN));
    }

    @Override
    @Nullable Direction targetOf(BlockState state, @Nullable Direction side) {
        return state.getValue(side == state.getValue(FACING) ? SECOND_FACING : FACING);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECOND_FACING);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    /** The front goes to the far side, as seen by whoever places it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        float pitch = context.getPlayer() == null ? 0 : context.getPlayer().getXRot();
        Direction ahead = pitch >= STEEP ? Direction.DOWN : pitch <= -STEEP ? Direction.UP : context.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, ahead).setValue(SECOND_FACING, ahead.getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(SECOND_FACING, rotation.rotate(state.getValue(SECOND_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(SECOND_FACING, mirror.mirror(state.getValue(SECOND_FACING)));
    }

    /** The wrench turns the front, see {@link WrenchItem}. */
    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (tool == ToolTypes.MONKEY_WRENCH) {
            Direction side = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
            level.setBlock(pos, level.getBlockState(pos).setValue(SECOND_FACING, side), Block.UPDATE_ALL);
            level.invalidateCapabilities(pos);
            return Hammerable.NORMAL_EFFORT;
        }
        return level.getBlockEntity(pos) instanceof FilterBlockEntity<?> filter ? filter.useTool(tool, context) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(line("wrench", ChatFormatting.DARK_GRAY));
        lines.add(line("monkey_wrench", ChatFormatting.DARK_GRAY));
        if (kind() != Kind.ITEM_FILTER && kind() != Kind.FORM_FILTER) return;
        lines.add(line("screwdriver", ChatFormatting.DARK_GRAY));
        lines.add(line("soft_hammer", ChatFormatting.DARK_GRAY));
    }
}
