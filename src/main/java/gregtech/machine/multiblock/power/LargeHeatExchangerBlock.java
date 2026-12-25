package gregtech.machine.multiblock.power;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockMainBlock;
import gregtech.machine.multiblock.process.LargeHeatExchangerProcess;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/** The main block of a large heat exchanger, in the middle of its lower layer. Its front is always at the bottom. */
public final class LargeHeatExchangerBlock extends MultiblockMainBlock {
    /** All machines need a north for a moment while they are created. No exchanger in the world ever has it. */
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.DOWN, Direction.NORTH);

    public LargeHeatExchangerBlock(MachineDefinition definition) {
        super(definition);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN));
    }

    long output() {
        return definition().parameters().getLong("gt.output");
    }

    LargeHeatExchangerProcess<Fluid> createProcess() {
        return new LargeHeatExchangerProcess<>(output(), FluidFuels.HOT);
    }

    @Override
    public DirectionProperty facingProperty() {
        return FACING;
    }

    @Override
    public boolean canTurn(BlockState state) {
        return false;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public LargeHeatExchangerBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeHeatExchangerBlockEntity(pos, state);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        boolean tellsMore = tool == ToolTypes.MAGNIFYING_GLASS
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof LargeHeatExchangerBlockEntity exchanger
                && exchanger.formation().isFormed();
        long effort = super.useTool(tool, context);
        if (tellsMore) ((LargeHeatExchangerBlockEntity) context.getLevel().getBlockEntity(context.getClickedPos())).inspect(context);
        return effort;
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        PowerTooltips.addHeatExchanger(output(), lines);
    }
}
