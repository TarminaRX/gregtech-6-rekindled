package gregtech.machine.multiblock.special;

import gregtech.energy.ElectricPort;
import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.basic.BasicMachineType;
import gregtech.machine.multiblock.LargeMachineBlock;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.processing.PacketLimits;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The main block of a fusion reactor. It has recipes like others, but light has to start them, and electricity comes out. */
public final class FusionReactorBlock extends LargeMachineBlock implements ElectricPort {
    public FusionReactorBlock(MachineDefinition definition, BasicMachineType type) {
        super(definition, type);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FusionReactorBlockEntity(pos, state);
    }

    /** As in the original, wires connect to the main block, although electricity only comes out of the ring. */
    @Override
    public boolean hasTerminal(BlockState state, Direction side) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        PacketLimits light = processSettings().limits();
        lines.add(MultiblockTooltips.line("input.up_to", ChatFormatting.GREEN,
                light.recommended(), EnergyType.LIGHT.unit(), light.minimum(), light.maximum()));
    }
}
