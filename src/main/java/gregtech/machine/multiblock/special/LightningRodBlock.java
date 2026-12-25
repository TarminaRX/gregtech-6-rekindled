package gregtech.machine.multiblock.special;

import gregtech.energy.EnergyType;
import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.MultiblockTooltips;
import gregtech.machine.multiblock.process.LightningRodProcess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

import java.util.List;

/**
 * The main block of a lightning rod, which gives electricity downwards.
 *
 * <p>As in the original, wires do not connect to it. Whatever takes the electricity has to be right below.
 */
public final class LightningRodBlock extends UprightMainBlock {
    public LightningRodBlock(MachineDefinition definition) {
        super(definition);
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        String unit = EnergyType.ELECTRICITY.unit();
        lines.add(MultiblockTooltips.line("output", ChatFormatting.GREEN, LightningRodProcess.VOLTAGE, unit, LightningRodProcess.MOST_PACKETS));
        lines.add(MultiblockTooltips.line("per_strike", ChatFormatting.WHITE, capacity(), unit));
    }

    /** What a stroke of lightning gives. */
    long capacity() {
        return definition().parameters().getLong("gt.capacity");
    }

    @Override
    public DirectionProperty facingProperty() {
        return DOWNWARDS;
    }

    @Override
    public LightningRodBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LightningRodBlockEntity(pos, state);
    }
}
