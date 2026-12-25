package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.multiblock.process.BedrockDrillProcess;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import java.util.List;

/** The main block of a bedrock drill, on top of its tower. */
public final class BedrockDrillBlock extends UprightMainBlock {
    public BedrockDrillBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public DirectionProperty facingProperty() {
        return UPWARDS;
    }

    @Override
    public BedrockDrillBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BedrockDrillBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BedrockDrillBlockEntity drill) drill.dropContents();
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof BedrockDrillBlockEntity drill)
                || !drill.formation().isFormed()) return super.useTool(tool, context);
        ToolTarget.tell(context, drill.describeLubricant());
        return LOOKING;
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        var input = BedrockDrillProcess.INPUT;
        lines.add(MultiblockTooltips.line("input", ChatFormatting.GREEN,
                input.recommended(), EnergyType.ROTATION.unit(), input.minimum(), input.maximum()));
    }
}
