package gregtech.machine.electric;

import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.RecentActivity;
import gregtech.machine.rotation.SteamTurbineBlock;
import gregtech.machine.rotation.TurbineMotion;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Turns whatever is in front of it. A monkey wrench changes the direction. */
public final class ElectricMotorBlock extends ElectricConverterBlock {
    public static final EnumProperty<TurbineMotion> MOTION = SteamTurbineBlock.MOTION;

    public ElectricMotorBlock(ConverterKind kind, MachineDefinition definition) {
        super(kind, definition);
        registerDefaultState(defaultBlockState().setValue(MOTION, TurbineMotion.STILL));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOTION);
    }

    @Override
    BlockState show(BlockState state, RecentActivity activity, ElectricConverterBlockEntity motor) {
        return state.setValue(MOTION, activity.isSometimesActive()
                ? TurbineMotion.of(motor.isCounterclockwise(), motor.process().isFast()) : TurbineMotion.STILL);
    }

    @Override
    boolean looksActive(BlockState state) {
        return state.getValue(MOTION) != TurbineMotion.STILL;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ElectricConverterBlockEntity motor)) return 0;
        if (tool == ToolTypes.MONKEY_WRENCH) motor.changeDirection();
        else if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, motor.isCounterclockwise() ? "rotation.counterclockwise" : "rotation.clockwise");
        return tool == ToolTypes.MONKEY_WRENCH ? Hammerable.NORMAL_EFFORT : LOOKING;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (state.getValue(FACING) == Direction.UP) state.getValue(MOTION).turn(entity);
    }
}
