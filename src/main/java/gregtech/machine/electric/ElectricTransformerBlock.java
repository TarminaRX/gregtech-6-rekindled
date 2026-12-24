package gregtech.machine.electric;

import gregtech.machine.MachineDefinition;
import gregtech.machine.rotation.RecentActivity;
import gregtech.tool.Hammerable;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Its front has the high voltage and all other sides the low one. A monkey wrench decides which of them it takes. */
public final class ElectricTransformerBlock extends ElectricConverterBlock {
    public static final EnumProperty<Activity> ACTIVITY = EnumProperty.create("activity", Activity.class);

    public ElectricTransformerBlock(ConverterKind kind, MachineDefinition definition) {
        super(kind, definition);
        registerDefaultState(defaultBlockState().setValue(ACTIVITY, Activity.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVITY);
    }

    @Override
    BlockState show(BlockState state, RecentActivity activity, ElectricConverterBlockEntity transformer) {
        return state.setValue(ACTIVITY, activity.isAlwaysActive() ? Activity.ALWAYS
                : activity.isSometimesActive() ? Activity.SOMETIMES : Activity.NONE);
    }

    @Override
    boolean looksActive(BlockState state) {
        return state.getValue(ACTIVITY) != Activity.NONE;
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ElectricConverterBlockEntity transformer)) return 0;
        if (tool == ToolTypes.MONKEY_WRENCH) transformer.reverse();
        else if (tool != ToolTypes.MAGNIFYING_GLASS) return 0;
        ToolTarget.tell(context, transformer.process().isReversed() ? "rotation.reversed" : "rotation.normal");
        return tool == ToolTypes.MONKEY_WRENCH ? Hammerable.NORMAL_EFFORT : LOOKING;
    }
}
