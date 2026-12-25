package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.multiblock.process.VonDaGraaggProcess;
import gregtech.tool.ToolProperties;
import gregtech.tool.ToolTarget;
import gregtech.tool.ToolTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import java.util.List;

/** The main block of a Von da Graagg generator, in the middle of its lowest layer. */
public final class VonDaGraaggBlock extends UprightMainBlock {
    public VonDaGraaggBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    public DirectionProperty facingProperty() {
        return DOWNWARDS;
    }

    @Override
    public VonDaGraaggBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VonDaGraaggBlockEntity(pos, state);
    }

    @Override
    public long useTool(ToolProperties tool, UseOnContext context) {
        if (tool != ToolTypes.MAGNIFYING_GLASS || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof VonDaGraaggBlockEntity generator)
                || !generator.formation().isFormed()) return super.useTool(tool, context);
        ToolTarget.tell(context, Component.translatableWithFallback(
                "message.gregtech.multiblock.square_radius", "Square Radius: %sm of 256m", generator.process().range()));
        return LOOKING;
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        var input = VonDaGraaggProcess.INPUT;
        lines.add(MultiblockTooltips.line("input", ChatFormatting.GREEN,
                input.recommended(), EnergyType.ELECTRICITY.unit(), input.minimum(), input.maximum()));
    }
}
