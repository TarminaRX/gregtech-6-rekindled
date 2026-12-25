package gregtech.machine.multiblock.power;

import gregtech.machine.MachineDefinition;
import gregtech.machine.multiblock.process.LargeDynamoProcess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** The main block of a large dynamo. An axle turns it from the front. */
public final class LargeDynamoBlock extends LargeConverterBlock {
    private static final int FULL_EFFICIENCY = 10_000;

    public LargeDynamoBlock(MachineDefinition definition) {
        super(definition);
    }

    LargeDynamoProcess createProcess() {
        return new LargeDynamoProcess(input(), output());
    }

    @Override
    public LargeDynamoBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LargeDynamoBlockEntity(pos, state);
    }

    @Override
    protected void addDetails(ItemStack stack, List<Component> lines) {
        LargeDynamoProcess process = createProcess();
        PowerTooltips.addInput(process.input(), "RU", lines);
        PowerTooltips.addOutput(process.output(), "EU", lines);
        PowerTooltips.addEfficiency(FULL_EFFICIENCY * output() / input(), lines);
        PowerTooltips.addFacing(lines);
    }
}
