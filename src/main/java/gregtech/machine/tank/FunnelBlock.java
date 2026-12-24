package gregtech.machine.tank;

import gregtech.block.Attachment;
import gregtech.fluid.FluidContainers;
import gregtech.machine.MachineDefinition;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import gregtech.tool.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import java.util.Map;

/** Empties the container that a player holds into the tank it stands or hangs on. */
public final class FunnelBlock extends FittingBlock {
    /** Everything but up. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;

    private static final Map<Direction, VoxelShape> SHAPES = Attachment.shapes(5, 7, 0, 11, 10, 6);

    static {
        SHAPES.put(Direction.DOWN, box(5, 0, 5, 11, 3, 11));
    }

    public FunnelBlock(MachineDefinition definition, boolean isPlastic) {
        super(definition, FACING, isPlastic);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** A bucket has to be emptied all at once. Other containers give as much as still fits. */
    @Override
    protected void use(Level level, BlockPos pos, IFluidHandler tank, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        FluidStack fluid = FluidContainers.contentsOf(held);
        if (!canHandle(fluid)) return;
        int fitting = tank.fill(fluid, FluidAction.SIMULATE);
        FluidContainers.drain(held, fitting).ifPresent(rest -> {
            tank.fill(fluid.copyWithAmount(fitting), FluidAction.EXECUTE);
            FluidContainers.replaceHeld(player, hand, rest);
            splash(level, pos);
        });
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.WRENCH) return 0;
        BlockPos pos = context.getClickedPos();
        Direction target = WrenchItem.targetSide(context.getClickedFace(), context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos)));
        if (!FACING.getPossibleValues().contains(target)) return 0;
        Level level = context.getLevel();
        level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(FACING, target));
        return Hammerable.NORMAL_EFFORT;
    }
}
