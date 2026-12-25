package gregtech.machine.storage;

import gregtech.machine.MachineDefinition;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Four drawers in one block. Each opens where its handle is. */
public final class DrawerBlock extends ContainerBlock implements ToolTarget {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public DrawerBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, facingTowardsPlayer(context));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DrawerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Direction front = state.getValue(FACING);
        if (hit.getDirection() != front) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DrawerBlockEntity drawers) {
            drawers.open(player, drawerAt(front, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos))));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 0 is above on the left, 1 next to it, and 2 and 3 are below. */
    static int drawerAt(Direction front, Vec3 hit) {
        double across = switch (front) {
            case DOWN, UP, SOUTH -> hit.x;
            case NORTH -> 1 - hit.x;
            case WEST -> hit.z;
            case EAST -> 1 - hit.z;
        };
        double down = switch (front) {
            case UP -> hit.z;
            case DOWN -> 1 - hit.z;
            default -> 1 - hit.y;
        };
        return (across > 0.5 ? 1 : 0) + (down > 0.5 ? 2 : 0);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MONKEY_WRENCH || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof DrawerBlockEntity drawers)) return 0;
        ToolTarget.tell(context, drawers.toggleSides() ? "container.access.sided" : "container.access.anywhere");
        return Hammerable.NORMAL_EFFORT;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(toolTooltip("monkey_wrench"));
        super.appendHoverText(stack, context, lines, flag);
        lines.add(toolTooltip("facing"));
    }
}
